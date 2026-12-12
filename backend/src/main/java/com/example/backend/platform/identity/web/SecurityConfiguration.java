package com.example.backend.platform.identity.web;

import com.example.backend.platform.identity.application.ApiTokenSignIn;
import com.example.backend.platform.identity.application.AttemptLimits;
import com.example.backend.platform.identity.application.Users;
import jakarta.servlet.DispatcherType;
import jakarta.servlet.http.HttpServletRequest;
import java.net.URI;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.security.autoconfigure.actuate.web.servlet.EndpointRequest;
import org.springframework.boot.web.server.context.WebServerApplicationContext;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpHeaders;
import org.springframework.http.HttpStatus;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.crypto.factory.PasswordEncoderFactories;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AnonymousAuthenticationFilter;
import org.springframework.security.web.authentication.AuthenticationEntryPointFailureHandler;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;
import org.springframework.security.web.util.matcher.OrRequestMatcher;
import org.springframework.web.context.WebApplicationContext;
import org.springframework.web.context.support.WebApplicationContextUtils;

@Configuration(proxyBeanMethods = false)
@EnableMethodSecurity
class SecurityConfiguration {

    private static final String FRAME_OPTIONS = "X-Frame-Options";

    @Bean
    @Order(0)
    SecurityFilterChain managementFilterChain(HttpSecurity http) {
        return http.securityMatcher(new OrRequestMatcher(
                        SecurityConfiguration::onManagementServer, EndpointRequest.toAnyEndpoint()))
                .authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sessions -> sessions.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .build();
    }

    private static boolean onManagementServer(HttpServletRequest request) {
        WebApplicationContext context =
                WebApplicationContextUtils.getWebApplicationContext(request.getServletContext());
        return context != null && WebServerApplicationContext.hasServerNamespace(context, "management");
    }

    @Bean
    @Order(1)
    SecurityFilterChain mailGatewayFilterChain(HttpSecurity http, @Value("${app.inbound-mail.token}") String token) {
        return http.securityMatcher("/api/inbound-mail")
                .authorizeHttpRequests(requests -> requests.anyRequest().hasRole("MAIL_GATEWAY"))
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sessions -> sessions.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(new MailGatewayAuthentication(token), AnonymousAuthenticationFilter.class)
                .exceptionHandling(exceptions ->
                        exceptions.authenticationEntryPoint(new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED)))
                .build();
    }

    @Bean
    @Order(2)
    SecurityFilterChain webhookFilterChain(HttpSecurity http) {
        return http.securityMatcher(
                        "/api/webhooks/*",
                        "/api/alert-intake/*",
                        OAuthDiscoveryController.TOKEN,
                        OAuthDiscoveryController.REGISTRATION)
                .authorizeHttpRequests(requests -> requests.anyRequest().permitAll())
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sessions -> sessions.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .build();
    }

    @Bean
    @Order(3)
    SecurityFilterChain apiTokenFilterChain(
            HttpSecurity http, ApiTokenSignIn signIn, @Value("${app.base-url}") URI baseUrl) {
        var unauthorized = new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED);
        String challenge = "Bearer resource_metadata=\""
                + baseUrl.resolve("/")
                        .resolve(OAuthDiscoveryController.RESOURCE_METADATA.substring(1) + ApiTokenAuthentication.TOOLS)
                + "\"";
        return http.securityMatcher(ApiTokenAuthentication.BEARER_REQUESTS)
                .authorizeHttpRequests(requests -> requests.requestMatchers("/api/account/**", "/api/auth/**")
                        .denyAll()
                        .anyRequest()
                        .authenticated())
                .csrf(csrf -> csrf.disable())
                .sessionManagement(sessions -> sessions.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .addFilterBefore(new ApiTokenAuthentication(signIn), AnonymousAuthenticationFilter.class)
                .exceptionHandling(exceptions -> exceptions.authenticationEntryPoint((request, response, exception) -> {
                    if (request.getRequestURI().equals(ApiTokenAuthentication.TOOLS)) {
                        response.setHeader(HttpHeaders.WWW_AUTHENTICATE, challenge);
                    }
                    unauthorized.commence(request, response, exception);
                }))
                .build();
    }

    @Bean
    @Order(4)
    SecurityFilterChain securityFilterChain(HttpSecurity http, Users users, AttemptLimits limits) {
        var unauthorized = new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED);
        var signInLimit = new SignInLimit(limits);
        var csrfTokens = CookieCsrfTokenRepository.withHttpOnlyFalse();
        return http.authorizeHttpRequests(requests -> requests.dispatcherTypeMatchers(DispatcherType.ASYNC)
                        .permitAll()
                        .requestMatchers(
                                "/livez",
                                "/readyz",
                                "/error",
                                "/api/auth/me",
                                "/api/branding",
                                "/api/branding/logo",
                                "/api/account-setup/*",
                                "/api/password-reset",
                                "/api/sign-up",
                                OAuthDiscoveryController.RESOURCE_METADATA,
                                OAuthDiscoveryController.RESOURCE_METADATA + ApiTokenAuthentication.TOOLS,
                                OAuthDiscoveryController.SERVER_METADATA)
                        .permitAll()
                        .requestMatchers("/api/**")
                        .authenticated()
                        .anyRequest()
                        .denyAll())
                .csrf(csrf -> csrf.spa().csrfTokenRepository(csrfTokens))
                .headers(headers -> headers.frameOptions(frames -> frames.disable())
                        .addHeaderWriter((request, response) -> {
                            if (!response.containsHeader(FRAME_OPTIONS)) {
                                response.setHeader(FRAME_OPTIONS, "DENY");
                            }
                        })
                        .contentSecurityPolicy(
                                csp -> csp.policyDirectives("default-src 'none'; frame-ancestors 'none'; sandbox")))
                .formLogin(login -> login.loginProcessingUrl(SignInLimit.LOGIN)
                        .usernameParameter(SignInLimit.EMAIL)
                        .passwordParameter("password")
                        .successHandler((request, response, authentication) -> {
                            signInLimit.signedIn(request);
                            response.setStatus(HttpStatus.NO_CONTENT.value());
                        })
                        .failureHandler(new AuthenticationEntryPointFailureHandler(unauthorized))
                        .permitAll())
                .addFilterBefore(signInLimit, UsernamePasswordAuthenticationFilter.class)
                .logout(logout -> logout.logoutUrl("/api/auth/logout")
                        .logoutSuccessHandler((request, response, authentication) -> {
                            csrfTokens.saveToken(csrfTokens.generateToken(request), request, response);
                            response.setStatus(HttpStatus.NO_CONTENT.value());
                        }))
                .addFilterAfter(new SignedInAccountRefresh(users), SecurityContextHolderFilter.class)
                .exceptionHandling(exceptions -> exceptions.authenticationEntryPoint(unauthorized))
                .build();
    }

    @Bean
    PasswordEncoder passwordEncoder() {
        return PasswordEncoderFactories.createDelegatingPasswordEncoder();
    }
}

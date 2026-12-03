package com.example.backend.operator.web;

import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.operator.application.Operators;
import com.example.backend.operator.application.SignedInOperator;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.annotation.Order;
import org.springframework.http.HttpStatus;
import org.springframework.security.authentication.ProviderManager;
import org.springframework.security.authentication.dao.DaoAuthenticationProvider;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.AuthenticationEntryPointFailureHandler;
import org.springframework.security.web.authentication.HttpStatusEntryPoint;
import org.springframework.security.web.context.SecurityContextHolderFilter;
import org.springframework.security.web.csrf.CookieCsrfTokenRepository;

@Configuration(proxyBeanMethods = false)
class OperatorSecurityConfiguration {

    static final String PATHS = "/api/operator/**";

    @Bean
    @Order(0)
    SecurityFilterChain operatorFilterChain(HttpSecurity http, Operators operators, PasswordEncoder encoder) {
        var unauthorized = new HttpStatusEntryPoint(HttpStatus.UNAUTHORIZED);
        var csrfTokens = CookieCsrfTokenRepository.withHttpOnlyFalse();
        UserDetailsService details = email -> EmailAddress.parse(email)
                .flatMap(operators::findByEmail)
                .map(SignedInOperator::new)
                .orElseThrow(() -> new UsernameNotFoundException("no operator with that email"));
        DaoAuthenticationProvider passwords = new DaoAuthenticationProvider(details);
        passwords.setPasswordEncoder(encoder);
        return http.securityMatcher(PATHS)
                .authorizeHttpRequests(requests -> requests.requestMatchers("/api/operator/auth/me")
                        .permitAll()
                        .anyRequest()
                        .hasRole("OPERATOR"))
                .csrf(csrf -> csrf.spa().csrfTokenRepository(csrfTokens))
                .headers(headers -> headers.contentSecurityPolicy(
                        csp -> csp.policyDirectives("default-src 'none'; frame-ancestors 'none'; sandbox")))
                .authenticationManager(new ProviderManager(passwords))
                .formLogin(login -> login.loginProcessingUrl("/api/operator/auth/login")
                        .usernameParameter("email")
                        .passwordParameter("password")
                        .successHandler((request, response, authentication) ->
                                response.setStatus(HttpStatus.NO_CONTENT.value()))
                        .failureHandler(new AuthenticationEntryPointFailureHandler(unauthorized))
                        .permitAll())
                .logout(logout -> logout.logoutUrl("/api/operator/auth/logout")
                        .logoutSuccessHandler((request, response, authentication) -> {
                            csrfTokens.saveToken(csrfTokens.generateToken(request), request, response);
                            response.setStatus(HttpStatus.NO_CONTENT.value());
                        }))
                .addFilterAfter(new SignedInOperatorRefresh(operators), SecurityContextHolderFilter.class)
                .exceptionHandling(exceptions -> exceptions.authenticationEntryPoint(unauthorized))
                .build();
    }
}

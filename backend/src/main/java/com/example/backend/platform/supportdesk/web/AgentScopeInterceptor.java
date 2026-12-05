package com.example.backend.platform.supportdesk.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.supportdesk.application.AgentScope;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.shared.domain.NotFoundException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import org.springframework.http.server.PathContainer;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;
import org.springframework.web.servlet.HandlerInterceptor;
import org.springframework.web.util.ServletRequestPathUtils;

@Component
class AgentScopeInterceptor implements HandlerInterceptor {

    static final Pattern SUPPORT_DESK_PATH =
            Pattern.compile("^/api/(?:support-desks/([A-Z][A-Z0-9]{1,9})|requests/([A-Z][A-Z0-9]{1,9})-\\d+)(?:/.*)?$");

    private final AgentScope scope;

    AgentScopeInterceptor(AgentScope scope) {
        this.scope = scope;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        Optional<SupportDeskKey> supportDesk = supportDeskOf(matchedPath(request));
        Optional<User> agent = signedInAgent();
        if (supportDesk.isPresent() && agent.isPresent() && !scope.handles(agent.get(), supportDesk.get())) {
            throw new NotFoundException("no supportDesk " + supportDesk.get().value());
        }
        return true;
    }

    private static String matchedPath(HttpServletRequest request) {
        return ServletRequestPathUtils.getParsedRequestPath(request).pathWithinApplication().elements().stream()
                .map(element ->
                        element instanceof PathContainer.PathSegment segment ? segment.valueToMatch() : element.value())
                .collect(Collectors.joining());
    }

    static Optional<SupportDeskKey> supportDeskOf(String path) {
        Matcher matcher = SUPPORT_DESK_PATH.matcher(path);
        if (!matcher.matches()) {
            return Optional.empty();
        }
        String key = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
        return Optional.of(new SupportDeskKey(key));
    }

    private static Optional<User> signedInAgent() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null
                && authentication.getPrincipal() instanceof SignedInUser signedIn
                && signedIn.user().role() == Role.AGENT) {
            return Optional.of(signedIn.user());
        }
        return Optional.empty();
    }
}

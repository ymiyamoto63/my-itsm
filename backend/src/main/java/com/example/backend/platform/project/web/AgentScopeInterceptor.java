package com.example.backend.platform.project.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.project.application.AgentScope;
import com.example.backend.platform.project.domain.ProjectKey;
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

    static final Pattern PROJECT_PATH =
            Pattern.compile("^/api/(?:projects/([A-Z][A-Z0-9]{1,9})|requests/([A-Z][A-Z0-9]{1,9})-\\d+)(?:/.*)?$");

    private final AgentScope scope;

    AgentScopeInterceptor(AgentScope scope) {
        this.scope = scope;
    }

    @Override
    public boolean preHandle(HttpServletRequest request, HttpServletResponse response, Object handler) {
        Optional<ProjectKey> project = projectOf(matchedPath(request));
        Optional<User> agent = signedInAgent();
        if (project.isPresent() && agent.isPresent() && !scope.handles(agent.get(), project.get())) {
            throw new NotFoundException("no project " + project.get().value());
        }
        return true;
    }

    private static String matchedPath(HttpServletRequest request) {
        return ServletRequestPathUtils.getParsedRequestPath(request).pathWithinApplication().elements().stream()
                .map(element ->
                        element instanceof PathContainer.PathSegment segment ? segment.valueToMatch() : element.value())
                .collect(Collectors.joining());
    }

    static Optional<ProjectKey> projectOf(String path) {
        Matcher matcher = PROJECT_PATH.matcher(path);
        if (!matcher.matches()) {
            return Optional.empty();
        }
        String key = matcher.group(1) != null ? matcher.group(1) : matcher.group(2);
        return Optional.of(new ProjectKey(key));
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

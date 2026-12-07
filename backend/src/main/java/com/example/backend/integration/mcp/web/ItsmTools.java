package com.example.backend.integration.mcp.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.selfservice.helpcenter.application.HelpCenter;
import com.example.backend.servicedesk.request.application.RequestPortal;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.domain.SearchTerms;
import java.time.Instant;
import java.util.List;
import org.springframework.ai.mcp.annotation.McpTool;
import org.springframework.ai.mcp.annotation.McpToolParam;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Component;

@Component
class ItsmTools {

    record Article(String itService, String title, String body, String path) {}

    record Articles(List<Article> articles) {}

    record Comment(String author, boolean staff, boolean internal, String body, Instant at) {}

    record Request(
            String key,
            String summary,
            String details,
            String type,
            String status,
            String reporter,
            Instant createdAt,
            Instant updatedAt,
            String path,
            List<Comment> comments) {}

    record RequestSummary(String key, String summary, String status, Instant updatedAt, String path) {}

    record Requests(List<RequestSummary> requests) {}

    private final HelpCenter helpCenter;
    private final RequestPortal portal;

    ItsmTools(HelpCenter helpCenter, RequestPortal portal) {
        this.helpCenter = helpCenter;
        this.portal = portal;
    }

    @McpTool(
            name = "search_articles",
            description = "Searches the knowledge articles the signed-in user may read and returns their text.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, openWorldHint = false))
    Articles searchArticles(@McpToolParam(description = "Words to search for") String query) {
        return new Articles(helpCenter.search(signedIn(), new SearchTerms(query)).articles().stream()
                .map(found -> new Article(
                        found.itService().key().value(),
                        found.article().title(),
                        found.article().body(),
                        "/portal/" + found.itService().key().value() + "/articles/"
                                + found.article().id().value()))
                .toList());
    }

    @McpTool(
            name = "get_request",
            description = "Reads one request the signed-in user may see, with the comments they may see.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, openWorldHint = false))
    Request getRequest(@McpToolParam(description = "The request key, such as NET-12") String key) {
        User viewer = signedIn();
        RequestKey requestKey = RequestKey.parse(key);
        ServiceRequest request = portal.get(viewer, requestKey);
        return new Request(
                request.key().value(),
                request.content().summary(),
                request.content().details(),
                request.requestTypeName(),
                request.status().name(),
                request.reporter().displayName(),
                request.createdAt(),
                request.updatedAt(),
                "/requests/" + request.key().value(),
                portal.activity(viewer, requestKey).stream()
                        .flatMap(activity -> commentOf(activity).stream())
                        .toList());
    }

    @McpTool(
            name = "list_my_requests",
            description = "Lists the requests the signed-in user reported or that were shared with them, newest first.",
            annotations = @McpTool.McpAnnotations(readOnlyHint = true, openWorldHint = false))
    Requests listMyRequests() {
        return new Requests(portal.listMine(signedIn()).stream()
                .map(request -> new RequestSummary(
                        request.key().value(),
                        request.content().summary(),
                        request.status().name(),
                        request.updatedAt(),
                        "/requests/" + request.key().value()))
                .toList());
    }

    private static List<Comment> commentOf(Activity activity) {
        if (activity.change() instanceof ActivityChange.Commented comment && !comment.deleted()) {
            return List.of(new Comment(
                    activity.actor()
                            .person()
                            .map(person -> person.displayName())
                            .orElse("自動化ルール"),
                    activity.actor().isStaff(),
                    comment.internal(),
                    comment.body(),
                    activity.at()));
        }
        return List.of();
    }

    private static User signedIn() {
        Authentication authentication = SecurityContextHolder.getContext().getAuthentication();
        if (authentication != null && authentication.getPrincipal() instanceof SignedInUser signedIn) {
            return signedIn.user();
        }
        throw new AccessDeniedException("the tools need a signed-in user");
    }
}

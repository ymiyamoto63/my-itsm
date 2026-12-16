package com.example.backend.servicedesk.request.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.servicedesk.request.application.RequestPortal;
import com.example.backend.servicedesk.request.domain.CustomerRequestFilter;
import com.example.backend.servicedesk.request.domain.CustomerRequestPage;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.shared.domain.SearchTerms;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class RequestController {

    private final RequestResponses responses;
    private final RequestPortal portal;

    record SharingBody(@Nullable UUID sharedWith) {}

    RequestController(RequestPortal portal, RequestResponses responses) {
        this.responses = responses;
        this.portal = portal;
    }

    @PostMapping("/api/services/{itServiceKey}/requests")
    ResponseEntity<RequestResponse> submit(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String itServiceKey,
            @Valid @RequestBody SubmitRequestRequest request) {
        RequestResponse created = responses.of(
                portal.submit(
                        signedIn.user(),
                        new ItServiceKey(itServiceKey),
                        new RequestTypeId(request.requestTypeId()),
                        request.summary(),
                        request.details(),
                        request.values(),
                        request.sharedWith(),
                        AttachmentResponse.idsOf(request.attachmentIds()),
                        request.assets()),
                signedIn.user());
        return ResponseEntity.created(URI.create("/api/requests/" + created.key()))
                .body(created);
    }

    @GetMapping("/api/requests/mine")
    List<RequestResponse> mine(@AuthenticationPrincipal SignedInUser signedIn) {
        return responses.list(portal.listMine(signedIn.user()), signedIn.user());
    }

    @GetMapping("/api/my-requests")
    MyRequestsResponse myRequests(
            @AuthenticationPrincipal SignedInUser signedIn,
            @RequestParam(defaultValue = "MINE") CustomerRequestFilter.View view,
            @RequestParam(required = false) @Nullable UUID group,
            @RequestParam(defaultValue = "ALL") CustomerRequestFilter.Progress progress,
            @RequestParam(defaultValue = "") String text,
            @RequestParam(defaultValue = "100") int limit) {
        CustomerRequestFilter filter = new CustomerRequestFilter(view, group, progress, new SearchTerms(text), limit);
        CustomerRequestPage page = portal.findMine(signedIn.user(), filter);
        return MyRequestsResponse.of(page, responses.list(page.requests(), signedIn.user()));
    }

    @GetMapping("/api/requests/{key}")
    RequestResponse get(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        return responses.of(portal.get(signedIn.user(), RequestKey.parse(key)), signedIn.user());
    }

    @GetMapping("/api/requests/{key}/activity")
    List<ActivityResponse> activity(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        return portal.activity(signedIn.user(), RequestKey.parse(key)).stream()
                .map(activity -> ActivityResponse.of(activity, signedIn.user()))
                .toList();
    }

    @PostMapping("/api/requests/{key}/replies")
    @ResponseStatus(HttpStatus.CREATED)
    ActivityResponse reply(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody ReplyRequest request) {
        return ActivityResponse.of(
                portal.reply(
                        signedIn.user(),
                        RequestKey.parse(key),
                        request.body(),
                        AttachmentResponse.idsOf(request.attachmentIds())),
                signedIn.user());
    }

    @PutMapping("/api/requests/{key}/sharing")
    RequestResponse share(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @RequestBody SharingBody request) {
        return responses.of(
                portal.share(signedIn.user(), RequestKey.parse(key), request.sharedWith()), signedIn.user());
    }

    @PostMapping("/api/requests/{key}/resolve")
    RequestResponse resolve(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        return responses.of(portal.resolve(signedIn.user(), RequestKey.parse(key)), signedIn.user());
    }

    @PostMapping("/api/requests/{key}/reopen")
    RequestResponse reopen(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        return responses.of(portal.reopen(signedIn.user(), RequestKey.parse(key)), signedIn.user());
    }
}

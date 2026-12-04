package com.example.backend.servicedesk.request.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.platform.project.domain.ProjectKey;
import com.example.backend.platform.project.domain.RequestTypeId;
import com.example.backend.servicedesk.request.application.RequestPortal;
import com.example.backend.servicedesk.request.domain.RequestKey;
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
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class RequestController {

    private final RequestPortal portal;

    record SharingBody(@Nullable UUID organizationId) {

        @Nullable
        OrganizationId organization() {
            return organizationId == null ? null : new OrganizationId(organizationId);
        }
    }

    RequestController(RequestPortal portal) {
        this.portal = portal;
    }

    @PostMapping("/api/projects/{projectKey}/requests")
    ResponseEntity<RequestResponse> submit(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String projectKey,
            @Valid @RequestBody SubmitRequestRequest request) {
        RequestResponse created = RequestResponse.of(
                portal.submit(
                        signedIn.user(),
                        new ProjectKey(projectKey),
                        new RequestTypeId(request.requestTypeId()),
                        request.summary(),
                        request.details(),
                        request.values(),
                        request.organization(),
                        AttachmentResponse.idsOf(request.attachmentIds())),
                signedIn.user());
        return ResponseEntity.created(URI.create("/api/requests/" + created.key()))
                .body(created);
    }

    @GetMapping("/api/requests/mine")
    List<RequestResponse> mine(@AuthenticationPrincipal SignedInUser signedIn) {
        return portal.listMine(signedIn.user()).stream()
                .map(request -> RequestResponse.of(request, signedIn.user()))
                .toList();
    }

    @GetMapping("/api/requests/{key}")
    RequestResponse get(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        return RequestResponse.of(portal.get(signedIn.user(), RequestKey.parse(key)), signedIn.user());
    }

    @GetMapping("/api/requests/{key}/activity")
    List<ActivityResponse> activity(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        return portal.activity(signedIn.user(), RequestKey.parse(key)).stream()
                .map(ActivityResponse::of)
                .toList();
    }

    @PostMapping("/api/requests/{key}/replies")
    @ResponseStatus(HttpStatus.CREATED)
    ActivityResponse reply(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody ReplyRequest request) {
        return ActivityResponse.of(portal.reply(
                signedIn.user(),
                RequestKey.parse(key),
                request.body(),
                AttachmentResponse.idsOf(request.attachmentIds())));
    }

    @PutMapping("/api/requests/{key}/sharing")
    RequestResponse share(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @RequestBody SharingBody request) {
        return RequestResponse.of(
                portal.share(signedIn.user(), RequestKey.parse(key), request.organization()), signedIn.user());
    }

    @PostMapping("/api/requests/{key}/resolve")
    RequestResponse resolve(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        return RequestResponse.of(portal.resolve(signedIn.user(), RequestKey.parse(key)), signedIn.user());
    }

    @PostMapping("/api/requests/{key}/reopen")
    RequestResponse reopen(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        return RequestResponse.of(portal.reopen(signedIn.user(), RequestKey.parse(key)), signedIn.user());
    }
}

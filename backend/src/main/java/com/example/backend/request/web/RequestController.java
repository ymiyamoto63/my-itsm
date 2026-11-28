package com.example.backend.request.web;

import com.example.backend.identity.application.SignedInUser;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.project.domain.RequestTypeId;
import com.example.backend.request.application.RequestPortal;
import com.example.backend.request.domain.RequestKey;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class RequestController {

    private final RequestPortal portal;

    RequestController(RequestPortal portal) {
        this.portal = portal;
    }

    @PostMapping("/api/projects/{projectKey}/requests")
    ResponseEntity<RequestResponse> submit(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String projectKey,
            @Valid @RequestBody SubmitRequestRequest request) {
        RequestResponse created = RequestResponse.of(portal.submit(
                signedIn.user(),
                new ProjectKey(projectKey),
                new RequestTypeId(request.requestTypeId()),
                request.summary(),
                request.details(),
                request.values()));
        return ResponseEntity.created(URI.create("/api/requests/" + created.key()))
                .body(created);
    }

    @GetMapping("/api/requests/mine")
    List<RequestResponse> mine(@AuthenticationPrincipal SignedInUser signedIn) {
        return portal.listMine(signedIn.user()).stream()
                .map(RequestResponse::of)
                .toList();
    }

    @GetMapping("/api/requests/{key}")
    RequestResponse get(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        return RequestResponse.of(portal.get(signedIn.user(), RequestKey.parse(key)));
    }

    @GetMapping("/api/requests/{key}/activity")
    List<ActivityResponse> activity(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        return portal.activity(signedIn.user(), RequestKey.parse(key)).stream()
                .map(ActivityResponse::of)
                .toList();
    }
}

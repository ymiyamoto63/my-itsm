package com.example.backend.servicedesk.link.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.servicedesk.link.application.RequestLinking;
import com.example.backend.servicedesk.link.domain.RequestLinkId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class RequestLinkController {

    private final RequestLinking linking;

    RequestLinkController(RequestLinking linking) {
        this.linking = linking;
    }

    @GetMapping("/api/requests/{key}/links")
    List<RequestLinkResponse> list(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        return RequestLinkResponse.of(linking.linksOf(signedIn.user(), RequestKey.parse(key)));
    }

    @PostMapping("/api/requests/{key}/links")
    List<RequestLinkResponse> link(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody LinkRequest request) {
        return RequestLinkResponse.of(linking.link(
                signedIn.user(),
                RequestKey.parse(key),
                request.kind(),
                RequestKey.parse(request.target()),
                request.closeAsDuplicate()));
    }

    @DeleteMapping("/api/requests/{key}/links/{id}")
    List<RequestLinkResponse> unlink(
            @AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key, @PathVariable UUID id) {
        return RequestLinkResponse.of(linking.unlink(signedIn.user(), RequestKey.parse(key), new RequestLinkId(id)));
    }
}

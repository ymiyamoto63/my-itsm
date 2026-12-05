package com.example.backend.platform.supportdesk.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.supportdesk.application.SupportDeskAdministration;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/support-desks")
class SupportDeskController {

    private final SupportDeskAdministration administration;

    SupportDeskController(SupportDeskAdministration administration) {
        this.administration = administration;
    }

    @GetMapping
    List<SupportDeskResponse> list(@AuthenticationPrincipal SignedInUser signedIn) {
        return administration.listSupportDesksFor(signedIn.user()).stream()
                .map(supportDesk -> SupportDeskResponse.of(supportDesk, signedIn.user()))
                .toList();
    }

    @PostMapping
    ResponseEntity<SupportDeskResponse> create(
            @AuthenticationPrincipal SignedInUser signedIn, @Valid @RequestBody SupportDeskRequest request) {
        SupportDeskResponse created = SupportDeskResponse.of(
                administration.createSupportDesk(
                        new SupportDeskKey(request.key()), request.toDetails(), signedIn.user()),
                signedIn.user());
        return ResponseEntity.created(URI.create("/api/support-desks/" + created.key()))
                .body(created);
    }

    @GetMapping("/{key}")
    SupportDeskResponse get(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        return SupportDeskResponse.of(
                administration.getSupportDeskFor(signedIn.user(), new SupportDeskKey(key)), signedIn.user());
    }

    @PutMapping("/{key}")
    SupportDeskResponse update(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody SupportDeskDetailsRequest request) {
        return SupportDeskResponse.of(
                administration.updateSupportDesk(new SupportDeskKey(key), request.toDetails(), signedIn.user()),
                signedIn.user());
    }

    @PutMapping("/{key}/portal")
    SupportDeskResponse updatePortal(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody PortalRequest request) {
        return SupportDeskResponse.of(
                administration.updatePortal(new SupportDeskKey(key), request.toLook(), signedIn.user()),
                signedIn.user());
    }

    @GetMapping("/{key}/calendar")
    CalendarResponse calendar(@PathVariable String key) {
        return CalendarResponse.of(administration.getCalendar(new SupportDeskKey(key)));
    }

    @PutMapping("/{key}/calendar")
    CalendarResponse updateCalendar(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody CalendarRequest request) {
        return CalendarResponse.of(
                administration.updateCalendar(new SupportDeskKey(key), request.toCalendar(), signedIn.user()));
    }

    @GetMapping("/{key}/email-channel")
    EmailChannelResponse emailChannel(@PathVariable String key) {
        return EmailChannelResponse.of(administration.getEmailChannel(new SupportDeskKey(key)));
    }

    @PutMapping("/{key}/email-channel")
    EmailChannelResponse updateEmailChannel(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody EmailChannelBody body) {
        return EmailChannelResponse.of(Optional.of(
                administration.updateEmailChannel(new SupportDeskKey(key), body.toChannel(), signedIn.user())));
    }

    @DeleteMapping("/{key}/email-channel")
    ResponseEntity<Void> deleteEmailChannel(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        administration.deleteEmailChannel(new SupportDeskKey(key), signedIn.user());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{key}/request-types")
    List<RequestTypeResponse> requestTypes(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        return administration.listRequestTypesFor(signedIn.user(), new SupportDeskKey(key)).stream()
                .map(RequestTypeResponse::of)
                .toList();
    }

    @PostMapping("/{key}/request-types")
    ResponseEntity<RequestTypeResponse> createRequestType(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody RequestTypeRequest request) {
        RequestTypeResponse created = RequestTypeResponse.of(
                administration.createRequestType(new SupportDeskKey(key), request.toDraft(), signedIn.user()));
        return ResponseEntity.created(URI.create("/api/support-desks/" + key + "/request-types/" + created.id()))
                .body(created);
    }

    @GetMapping("/{key}/request-types/{id}")
    RequestTypeResponse requestType(
            @AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key, @PathVariable UUID id) {
        return RequestTypeResponse.of(
                administration.getRequestTypeFor(signedIn.user(), new SupportDeskKey(key), new RequestTypeId(id)));
    }

    @PutMapping("/{key}/request-types/{id}")
    RequestTypeResponse updateRequestType(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @PathVariable UUID id,
            @Valid @RequestBody RequestTypeRequest request) {
        return RequestTypeResponse.of(administration.updateRequestType(
                new SupportDeskKey(key), new RequestTypeId(id), request.toDraft(), signedIn.user()));
    }

    @DeleteMapping("/{key}/request-types/{id}")
    ResponseEntity<Void> deleteRequestType(
            @AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key, @PathVariable UUID id) {
        administration.deleteRequestType(new SupportDeskKey(key), new RequestTypeId(id), signedIn.user());
        return ResponseEntity.noContent().build();
    }
}

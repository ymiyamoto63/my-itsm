package com.example.backend.platform.itservice.web;

import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.department.domain.PortalUrl;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServiceAdministration;
import com.example.backend.platform.itservice.domain.ItService;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.Map;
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
@RequestMapping("/api/services")
class ItServiceController {

    private final ItServiceAdministration administration;

    ItServiceController(ItServiceAdministration administration) {
        this.administration = administration;
    }

    @GetMapping
    List<ItServiceResponse> list(@AuthenticationPrincipal SignedInUser signedIn) {
        Map<DepartmentId, PortalUrl> portals = administration.departmentPortals();
        return administration.listItServicesFor(signedIn.user()).stream()
                .map(itService -> respond(itService, signedIn.user(), portals))
                .toList();
    }

    @PostMapping
    ResponseEntity<ItServiceResponse> create(
            @AuthenticationPrincipal SignedInUser signedIn, @Valid @RequestBody ItServiceRequest request) {
        ItServiceResponse created = respond(
                administration.createItService(new ItServiceKey(request.key()), request.toDetails(), signedIn.user()),
                signedIn.user());
        return ResponseEntity.created(URI.create("/api/services/" + created.key()))
                .body(created);
    }

    @GetMapping("/{key}")
    ItServiceResponse get(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        return respond(administration.getItServiceFor(signedIn.user(), new ItServiceKey(key)), signedIn.user());
    }

    @PutMapping("/{key}")
    ItServiceResponse update(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody ItServiceDetailsRequest request) {
        return respond(
                administration.updateItService(new ItServiceKey(key), request.toDetails(), signedIn.user()),
                signedIn.user());
    }

    @PutMapping("/{key}/portal")
    ItServiceResponse updatePortal(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody PortalRequest request) {
        return respond(
                administration.updatePortal(new ItServiceKey(key), request.toLook(), signedIn.user()), signedIn.user());
    }

    @GetMapping("/{key}/email-channel")
    EmailChannelResponse emailChannel(@PathVariable String key) {
        return EmailChannelResponse.of(administration.getEmailChannel(new ItServiceKey(key)));
    }

    @PutMapping("/{key}/email-channel")
    EmailChannelResponse updateEmailChannel(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody EmailChannelBody body) {
        return EmailChannelResponse.of(Optional.of(
                administration.updateEmailChannel(new ItServiceKey(key), body.toChannel(), signedIn.user())));
    }

    @DeleteMapping("/{key}/email-channel")
    ResponseEntity<Void> deleteEmailChannel(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        administration.deleteEmailChannel(new ItServiceKey(key), signedIn.user());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{key}/request-types")
    List<RequestTypeResponse> requestTypes(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        return administration.listRequestTypesFor(signedIn.user(), new ItServiceKey(key)).stream()
                .map(RequestTypeResponse::of)
                .toList();
    }

    @PostMapping("/{key}/request-types")
    ResponseEntity<RequestTypeResponse> createRequestType(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody RequestTypeRequest request) {
        RequestTypeResponse created = RequestTypeResponse.of(
                administration.createRequestType(new ItServiceKey(key), request.toDraft(), signedIn.user()));
        return ResponseEntity.created(URI.create("/api/services/" + key + "/request-types/" + created.id()))
                .body(created);
    }

    @GetMapping("/{key}/request-types/{id}")
    RequestTypeResponse requestType(
            @AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key, @PathVariable UUID id) {
        return RequestTypeResponse.of(
                administration.getRequestTypeFor(signedIn.user(), new ItServiceKey(key), new RequestTypeId(id)));
    }

    @PutMapping("/{key}/request-types/{id}")
    RequestTypeResponse updateRequestType(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @PathVariable UUID id,
            @Valid @RequestBody RequestTypeRequest request) {
        return RequestTypeResponse.of(administration.updateRequestType(
                new ItServiceKey(key), new RequestTypeId(id), request.toDraft(), signedIn.user()));
    }

    @DeleteMapping("/{key}/request-types/{id}")
    ResponseEntity<Void> deleteRequestType(
            @AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key, @PathVariable UUID id) {
        administration.deleteRequestType(new ItServiceKey(key), new RequestTypeId(id), signedIn.user());
        return ResponseEntity.noContent().build();
    }

    private ItServiceResponse respond(ItService itService, User viewer) {
        return respond(itService, viewer, administration.departmentPortals());
    }

    private ItServiceResponse respond(ItService itService, User viewer, Map<DepartmentId, PortalUrl> portals) {
        PortalUrl portal = portals.get(itService.details().department());
        return ItServiceResponse.of(
                itService,
                viewer,
                administration.manages(viewer, itService.key()),
                portal == null ? null : portal.value());
    }
}

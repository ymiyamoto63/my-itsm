package com.example.backend.project.web;

import com.example.backend.identity.application.SignedInUser;
import com.example.backend.project.application.ProjectAdministration;
import com.example.backend.project.domain.ProjectDetails;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.project.domain.RequestTypeId;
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
@RequestMapping("/api/projects")
class ProjectController {

    private final ProjectAdministration administration;

    ProjectController(ProjectAdministration administration) {
        this.administration = administration;
    }

    @GetMapping
    List<ProjectResponse> list(@AuthenticationPrincipal SignedInUser signedIn) {
        return administration.listProjectsFor(signedIn.user()).stream()
                .map(ProjectResponse::of)
                .toList();
    }

    @PostMapping
    ResponseEntity<ProjectResponse> create(
            @AuthenticationPrincipal SignedInUser signedIn, @Valid @RequestBody ProjectRequest request) {
        ProjectResponse created = ProjectResponse.of(administration.createProject(
                new ProjectKey(request.key()),
                new ProjectDetails(request.name(), request.description()),
                signedIn.user()));
        return ResponseEntity.created(URI.create("/api/projects/" + created.key()))
                .body(created);
    }

    @GetMapping("/{key}")
    ProjectResponse get(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        return ProjectResponse.of(administration.getProjectFor(signedIn.user(), new ProjectKey(key)));
    }

    @PutMapping("/{key}")
    ProjectResponse update(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody ProjectDetailsRequest request) {
        return ProjectResponse.of(
                administration.updateProject(new ProjectKey(key), request.toDetails(), signedIn.user()));
    }

    @PutMapping("/{key}/portal")
    ProjectResponse updatePortal(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody PortalRequest request) {
        return ProjectResponse.of(administration.updatePortal(new ProjectKey(key), request.toLook(), signedIn.user()));
    }

    @GetMapping("/{key}/calendar")
    CalendarResponse calendar(@PathVariable String key) {
        return CalendarResponse.of(administration.getCalendar(new ProjectKey(key)));
    }

    @PutMapping("/{key}/calendar")
    CalendarResponse updateCalendar(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody CalendarRequest request) {
        return CalendarResponse.of(
                administration.updateCalendar(new ProjectKey(key), request.toCalendar(), signedIn.user()));
    }

    @GetMapping("/{key}/email-channel")
    EmailChannelResponse emailChannel(@PathVariable String key) {
        return EmailChannelResponse.of(
                administration.getEmailChannel(new ProjectKey(key)), administration.emailAddressDomain());
    }

    @PutMapping("/{key}/email-channel")
    EmailChannelResponse updateEmailChannel(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody EmailChannelBody body) {
        return EmailChannelResponse.of(
                Optional.of(administration.updateEmailChannel(new ProjectKey(key), body.toChannel(), signedIn.user())),
                administration.emailAddressDomain());
    }

    @DeleteMapping("/{key}/email-channel")
    ResponseEntity<Void> deleteEmailChannel(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        administration.deleteEmailChannel(new ProjectKey(key), signedIn.user());
        return ResponseEntity.noContent().build();
    }

    @GetMapping("/{key}/request-types")
    List<RequestTypeResponse> requestTypes(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        return administration.listRequestTypesFor(signedIn.user(), new ProjectKey(key)).stream()
                .map(RequestTypeResponse::of)
                .toList();
    }

    @PostMapping("/{key}/request-types")
    ResponseEntity<RequestTypeResponse> createRequestType(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody RequestTypeRequest request) {
        RequestTypeResponse created = RequestTypeResponse.of(
                administration.createRequestType(new ProjectKey(key), request.toDraft(), signedIn.user()));
        return ResponseEntity.created(URI.create("/api/projects/" + key + "/request-types/" + created.id()))
                .body(created);
    }

    @GetMapping("/{key}/request-types/{id}")
    RequestTypeResponse requestType(
            @AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key, @PathVariable UUID id) {
        return RequestTypeResponse.of(
                administration.getRequestTypeFor(signedIn.user(), new ProjectKey(key), new RequestTypeId(id)));
    }

    @PutMapping("/{key}/request-types/{id}")
    RequestTypeResponse updateRequestType(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @PathVariable UUID id,
            @Valid @RequestBody RequestTypeRequest request) {
        return RequestTypeResponse.of(administration.updateRequestType(
                new ProjectKey(key), new RequestTypeId(id), request.toDraft(), signedIn.user()));
    }

    @DeleteMapping("/{key}/request-types/{id}")
    ResponseEntity<Void> deleteRequestType(
            @AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key, @PathVariable UUID id) {
        administration.deleteRequestType(new ProjectKey(key), new RequestTypeId(id), signedIn.user());
        return ResponseEntity.noContent().build();
    }
}

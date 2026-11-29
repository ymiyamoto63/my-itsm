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
    List<ProjectResponse> list() {
        return administration.listProjects().stream().map(ProjectResponse::of).toList();
    }

    @PostMapping
    ResponseEntity<ProjectResponse> create(@Valid @RequestBody ProjectRequest request) {
        ProjectResponse created = ProjectResponse.of(administration.createProject(
                new ProjectKey(request.key()), new ProjectDetails(request.name(), request.description())));
        return ResponseEntity.created(URI.create("/api/projects/" + created.key()))
                .body(created);
    }

    @GetMapping("/{key}")
    ProjectResponse get(@PathVariable String key) {
        return ProjectResponse.of(administration.getProject(new ProjectKey(key)));
    }

    @PutMapping("/{key}")
    ProjectResponse update(@PathVariable String key, @Valid @RequestBody ProjectDetailsRequest request) {
        return ProjectResponse.of(administration.updateProject(new ProjectKey(key), request.toDetails()));
    }

    @PutMapping("/{key}/portal")
    ProjectResponse updatePortal(@PathVariable String key, @Valid @RequestBody PortalRequest request) {
        return ProjectResponse.of(administration.updatePortal(new ProjectKey(key), request.toLook()));
    }

    @GetMapping("/{key}/calendar")
    CalendarResponse calendar(@PathVariable String key) {
        return CalendarResponse.of(administration.getCalendar(new ProjectKey(key)));
    }

    @PutMapping("/{key}/calendar")
    CalendarResponse updateCalendar(@PathVariable String key, @Valid @RequestBody CalendarRequest request) {
        return CalendarResponse.of(administration.updateCalendar(new ProjectKey(key), request.toCalendar()));
    }

    @GetMapping("/{key}/email-channel")
    EmailChannelResponse emailChannel(@PathVariable String key) {
        return EmailChannelResponse.of(administration.getEmailChannel(new ProjectKey(key)));
    }

    @PutMapping("/{key}/email-channel")
    EmailChannelResponse updateEmailChannel(@PathVariable String key, @Valid @RequestBody EmailChannelBody body) {
        return EmailChannelResponse.of(
                Optional.of(administration.updateEmailChannel(new ProjectKey(key), body.toChannel())));
    }

    @DeleteMapping("/{key}/email-channel")
    ResponseEntity<Void> deleteEmailChannel(@PathVariable String key) {
        administration.deleteEmailChannel(new ProjectKey(key));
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
            @PathVariable String key, @Valid @RequestBody RequestTypeRequest request) {
        RequestTypeResponse created =
                RequestTypeResponse.of(administration.createRequestType(new ProjectKey(key), request.toDraft()));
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
            @PathVariable String key, @PathVariable UUID id, @Valid @RequestBody RequestTypeRequest request) {
        return RequestTypeResponse.of(
                administration.updateRequestType(new ProjectKey(key), new RequestTypeId(id), request.toDraft()));
    }

    @DeleteMapping("/{key}/request-types/{id}")
    ResponseEntity<Void> deleteRequestType(@PathVariable String key, @PathVariable UUID id) {
        administration.deleteRequestType(new ProjectKey(key), new RequestTypeId(id));
        return ResponseEntity.noContent().build();
    }
}

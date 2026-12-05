package com.example.backend.platform.department.web;

import com.example.backend.platform.department.application.DepartmentAdministration;
import com.example.backend.platform.department.domain.Department;
import com.example.backend.platform.department.domain.DepartmentDraft;
import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/departments")
class DepartmentController {

    record DepartmentBody(
            @NotNull String name,
            @Nullable UUID headId,
            @NotNull Set<UUID> memberIds) {

        DepartmentDraft toDraft() {
            return new DepartmentDraft(
                    name,
                    headId == null ? null : new UserId(headId),
                    memberIds.stream().map(UserId::new).collect(Collectors.toSet()));
        }
    }

    record Person(UUID id, String displayName) {

        static @Nullable Person of(@Nullable Participant participant) {
            return participant == null ? null : new Person(participant.id().value(), participant.displayName());
        }
    }

    record DepartmentResponse(
            UUID id, String name, @Nullable Person head, List<Person> members) {

        static DepartmentResponse of(Department department) {
            return new DepartmentResponse(
                    department.id().value(),
                    department.name(),
                    Person.of(department.head()),
                    department.members().stream()
                            .map(member -> new Person(member.id().value(), member.displayName()))
                            .toList());
        }
    }

    private final DepartmentAdministration administration;

    DepartmentController(DepartmentAdministration administration) {
        this.administration = administration;
    }

    @GetMapping
    List<DepartmentResponse> list() {
        return administration.list().stream().map(DepartmentResponse::of).toList();
    }

    @GetMapping("/{id}")
    DepartmentResponse get(@PathVariable UUID id) {
        return DepartmentResponse.of(administration.get(new DepartmentId(id)));
    }

    @PostMapping
    ResponseEntity<DepartmentResponse> create(
            @AuthenticationPrincipal SignedInUser signedIn, @Valid @RequestBody DepartmentBody body) {
        DepartmentResponse created = DepartmentResponse.of(administration.create(body.toDraft(), signedIn.user()));
        return ResponseEntity.created(URI.create("/api/departments/" + created.id()))
                .body(created);
    }

    @PutMapping("/{id}")
    DepartmentResponse change(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable UUID id,
            @Valid @RequestBody DepartmentBody body) {
        return DepartmentResponse.of(administration.change(new DepartmentId(id), body.toDraft(), signedIn.user()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        administration.delete(new DepartmentId(id), signedIn.user());
    }
}

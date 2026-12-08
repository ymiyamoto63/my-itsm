package com.example.backend.platform.department.web;

import com.example.backend.platform.department.application.DepartmentAdministration;
import com.example.backend.platform.department.domain.Department;
import com.example.backend.platform.department.domain.DepartmentDraft;
import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.department.domain.DepartmentMember;
import com.example.backend.platform.department.domain.DepartmentRole;
import com.example.backend.platform.department.domain.PortalUrl;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.shared.domain.InvalidInputException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;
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

    record MemberBody(@NotNull UUID userId, @NotNull DepartmentRole role) {}

    record DepartmentBody(
            @NotNull String name,
            @Nullable String portalUrl,
            @NotNull List<@NotNull @Valid MemberBody> members) {

        DepartmentDraft toDraft() {
            Map<UserId, DepartmentRole> roles = new HashMap<>();
            for (MemberBody member : members) {
                if (roles.put(new UserId(member.userId()), member.role()) != null) {
                    throw new InvalidInputException("member " + member.userId() + " is listed twice");
                }
            }
            return new DepartmentDraft(
                    name, portalUrl == null || portalUrl.isBlank() ? null : new PortalUrl(portalUrl), roles);
        }
    }

    record MemberResponse(UUID id, String displayName, DepartmentRole role) {

        static MemberResponse of(DepartmentMember member) {
            return new MemberResponse(
                    member.person().id().value(), member.person().displayName(), member.role());
        }
    }

    record DepartmentResponse(
            UUID id,
            String name,
            boolean administersSystem,
            @Nullable String portalUrl,
            List<MemberResponse> members) {

        static DepartmentResponse of(Department department) {
            PortalUrl portalUrl = department.portalUrl();
            return new DepartmentResponse(
                    department.id().value(),
                    department.name(),
                    department.administersSystem(),
                    portalUrl == null ? null : portalUrl.value(),
                    department.members().stream().map(MemberResponse::of).toList());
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

    @GetMapping("/{id}/calendar")
    CalendarResponse calendar(@PathVariable UUID id) {
        return CalendarResponse.of(administration.getCalendar(new DepartmentId(id)));
    }

    @PutMapping("/{id}/calendar")
    CalendarResponse updateCalendar(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable UUID id,
            @Valid @RequestBody CalendarRequest request) {
        return CalendarResponse.of(
                administration.updateCalendar(new DepartmentId(id), request.toCalendar(), signedIn.user()));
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

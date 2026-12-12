package com.example.backend.platform.team.web;

import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.team.application.TeamDirectory;
import com.example.backend.platform.team.domain.AssignmentMethod;
import com.example.backend.platform.team.domain.Team;
import com.example.backend.platform.team.domain.TeamDraft;
import com.example.backend.platform.team.domain.TeamId;
import com.example.backend.shared.domain.InvalidInputException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class TeamController {

    record TeamBody(
            @NotNull String name,
            @NotNull Set<@NotNull UUID> memberIds,
            @NotNull AssignmentMethod assignment,
            @Nullable String digestAddress) {

        TeamDraft toDraft() {
            return new TeamDraft(
                    name,
                    memberIds.stream().map(UserId::new).collect(Collectors.toSet()),
                    assignment,
                    digestAddress == null || digestAddress.isBlank()
                            ? null
                            : EmailAddress.parse(digestAddress)
                                    .orElseThrow(() -> new InvalidInputException("not an email address")));
        }
    }

    record Person(UUID id, String displayName) {}

    record TeamResponse(
            UUID id,
            String name,
            List<Person> members,
            AssignmentMethod assignment,
            @Nullable String digestAddress) {

        static TeamResponse of(Team team) {
            EmailAddress address = team.digestAddress();
            return new TeamResponse(
                    team.id().value(),
                    team.name(),
                    team.members().stream()
                            .map(member -> new Person(member.id().value(), member.displayName()))
                            .toList(),
                    team.assignment(),
                    address == null ? null : address.value());
        }
    }

    private final TeamDirectory directory;

    TeamController(TeamDirectory directory) {
        this.directory = directory;
    }

    @GetMapping("/api/services/{key}/teams")
    List<TeamResponse> list(@PathVariable String key) {
        return directory.list(new ItServiceKey(key)).stream()
                .map(TeamResponse::of)
                .toList();
    }

    @GetMapping("/api/departments/{id}/teams")
    List<TeamResponse> listOf(@PathVariable UUID id) {
        return directory.listOf(new DepartmentId(id)).stream()
                .map(TeamResponse::of)
                .toList();
    }

    @PostMapping("/api/departments/{id}/teams")
    @ResponseStatus(HttpStatus.CREATED)
    TeamResponse create(
            @AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id, @Valid @RequestBody TeamBody body) {
        return TeamResponse.of(directory.create(new DepartmentId(id), body.toDraft(), signedIn.user()));
    }

    @PutMapping("/api/teams/{id}")
    TeamResponse change(
            @AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id, @Valid @RequestBody TeamBody body) {
        return TeamResponse.of(directory.change(new TeamId(id), body.toDraft(), signedIn.user()));
    }

    @DeleteMapping("/api/teams/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable UUID id) {
        directory.delete(new TeamId(id), signedIn.user());
    }
}

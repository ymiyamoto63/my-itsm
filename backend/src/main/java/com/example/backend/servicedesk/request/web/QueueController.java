package com.example.backend.servicedesk.request.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.team.domain.TeamId;
import com.example.backend.servicedesk.request.application.RequestDesk;
import com.example.backend.servicedesk.request.domain.Label;
import com.example.backend.servicedesk.request.domain.QueueQuery;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.Seen;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springdoc.core.annotations.ParameterObject;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class QueueController {

    private final RequestDesk desk;

    QueueController(RequestDesk desk) {
        this.desk = desk;
    }

    @GetMapping("/api/queue")
    List<RequestResponse> queue(@AuthenticationPrincipal SignedInUser signedIn, @ParameterObject QueueQuery query) {
        return desk.queue(signedIn.user(), query.toFilter()).stream()
                .map(request -> RequestResponse.of(request, signedIn.user()))
                .toList();
    }

    @PostMapping("/api/requests/{key}/transitions")
    RequestResponse transition(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody TransitionRequest request) {
        return RequestResponse.of(
                desk.changeStatus(signedIn.user(), RequestKey.parse(key), request.status()), signedIn.user());
    }

    @PutMapping("/api/requests/{key}/assignee")
    RequestResponse assign(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody AssignRequest request) {
        return RequestResponse.of(
                desk.assign(signedIn.user(), RequestKey.parse(key), request.assignee(), request.seenAssignee()),
                signedIn.user());
    }

    record TeamRequest(
            @Nullable UUID teamId, @Valid @Nullable SeenTeam seen) {

        record SeenTeam(@Nullable UUID teamId) {}

        @Nullable
        Seen<TeamId> seenTeam() {
            if (seen == null) {
                return null;
            }
            UUID seenTeam = seen.teamId();
            return new Seen<>(seenTeam == null ? null : new TeamId(seenTeam));
        }
    }

    @PutMapping("/api/requests/{key}/team")
    RequestResponse assignTeam(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody TeamRequest request) {
        return RequestResponse.of(
                desk.assignTeam(
                        signedIn.user(),
                        RequestKey.parse(key),
                        request.teamId() == null ? null : new TeamId(request.teamId()),
                        request.seenTeam()),
                signedIn.user());
    }

    @PutMapping("/api/requests/{key}/priority")
    RequestResponse prioritize(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody PriorityRequest request) {
        return RequestResponse.of(
                desk.changePriority(signedIn.user(), RequestKey.parse(key), request.priority(), request.seenPriority()),
                signedIn.user());
    }

    @PutMapping("/api/requests/{key}/labels")
    RequestResponse label(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody LabelsRequest request) {
        return RequestResponse.of(
                desk.changeLabels(signedIn.user(), RequestKey.parse(key), request.toLabels(), request.seenLabels()),
                signedIn.user());
    }

    @GetMapping("/api/labels")
    List<String> labels(
            @AuthenticationPrincipal SignedInUser signedIn, @RequestParam(defaultValue = "") String prefix) {
        return desk.labelsStartingWith(signedIn.user(), prefix).stream()
                .map(Label::value)
                .toList();
    }

    @PostMapping("/api/requests/{key}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    ActivityResponse comment(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody CommentRequest request) {
        return ActivityResponse.of(
                desk.comment(
                        signedIn.user(),
                        RequestKey.parse(key),
                        request.body(),
                        request.internal(),
                        AttachmentResponse.idsOf(request.attachmentIds()),
                        request.mentioned()),
                signedIn.user());
    }
}

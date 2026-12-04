package com.example.backend.servicedesk.request.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.team.domain.TeamId;
import com.example.backend.servicedesk.request.application.RequestDesk;
import com.example.backend.servicedesk.request.domain.Label;
import com.example.backend.servicedesk.request.domain.QueueQuery;
import com.example.backend.servicedesk.request.domain.RequestKey;
import jakarta.validation.Valid;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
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
    List<RequestResponse> queue(@AuthenticationPrincipal SignedInUser signedIn, QueueQuery query) {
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
            @RequestBody AssignRequest request) {
        return RequestResponse.of(
                desk.assign(signedIn.user(), RequestKey.parse(key), request.assignee()), signedIn.user());
    }

    record TeamRequest(@Nullable UUID teamId) {}

    @PutMapping("/api/requests/{key}/team")
    RequestResponse assignTeam(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @RequestBody TeamRequest request) {
        return RequestResponse.of(
                desk.assignTeam(
                        signedIn.user(),
                        RequestKey.parse(key),
                        request.teamId() == null ? null : new TeamId(request.teamId())),
                signedIn.user());
    }

    @PutMapping("/api/requests/{key}/priority")
    RequestResponse prioritize(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody PriorityRequest request) {
        return RequestResponse.of(
                desk.changePriority(signedIn.user(), RequestKey.parse(key), request.priority()), signedIn.user());
    }

    @PutMapping("/api/requests/{key}/labels")
    RequestResponse label(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody LabelsRequest request) {
        return RequestResponse.of(
                desk.changeLabels(signedIn.user(), RequestKey.parse(key), request.toLabels()), signedIn.user());
    }

    @GetMapping("/api/labels")
    List<String> labels(
            @AuthenticationPrincipal SignedInUser signedIn, @RequestParam(defaultValue = "") String prefix) {
        return desk.labelsStartingWith(signedIn.user(), prefix).stream()
                .map(Label::value)
                .toList();
    }

    @PutMapping("/api/requests/{key}/problem")
    RequestResponse linkProblem(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @RequestBody ProblemRequest request) {
        return RequestResponse.of(
                desk.linkProblem(signedIn.user(), RequestKey.parse(key), request.key()), signedIn.user());
    }

    @GetMapping("/api/requests/{key}/incidents")
    List<RequestResponse> incidents(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        return desk.incidents(RequestKey.parse(key)).stream()
                .map(request -> RequestResponse.of(request, signedIn.user()))
                .toList();
    }

    @PostMapping("/api/requests/{key}/comments")
    @ResponseStatus(HttpStatus.CREATED)
    ActivityResponse comment(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody CommentRequest request) {
        return ActivityResponse.of(desk.comment(
                signedIn.user(),
                RequestKey.parse(key),
                request.body(),
                request.internal(),
                AttachmentResponse.idsOf(request.attachmentIds()),
                request.mentioned()));
    }
}

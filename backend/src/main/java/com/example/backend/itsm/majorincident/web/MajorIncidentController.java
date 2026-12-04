package com.example.backend.itsm.majorincident.web;

import com.example.backend.itsm.majorincident.application.MajorIncidentDesk;
import com.example.backend.itsm.majorincident.domain.DeclaredIncident;
import com.example.backend.itsm.majorincident.domain.MajorIncident;
import com.example.backend.itsm.majorincident.domain.Review;
import com.example.backend.itsm.majorincident.domain.ReviewDraft;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class MajorIncidentController {

    record ReviewBody(@NotNull String cause, @NotNull String actions) {}

    record ReviewResponse(String cause, String actions, String reviewedBy, Instant reviewedAt) {

        static @Nullable ReviewResponse of(@Nullable Review review) {
            return review == null
                    ? null
                    : new ReviewResponse(
                            review.draft().cause(),
                            review.draft().actions(),
                            review.reviewedBy().displayName(),
                            review.reviewedAt());
        }
    }

    record IncidentResponse(
            String declaredBy, Instant declaredAt, @Nullable ReviewResponse review) {

        static IncidentResponse of(MajorIncident incident) {
            return new IncidentResponse(
                    incident.declaredBy().displayName(), incident.declaredAt(), ReviewResponse.of(incident.review()));
        }
    }

    record OfRequest(@Nullable IncidentResponse incident) {}

    record Status(String name, StatusCategory category) {}

    record DeclaredResponse(
            String key,
            String summary,
            Status status,
            @Nullable String assignee,
            String declaredBy,
            Instant declaredAt,
            @Nullable ReviewResponse review) {

        static DeclaredResponse of(DeclaredIncident declared) {
            ServiceRequest request = declared.request();
            MajorIncident incident = declared.incident();
            Participant assignee = request.assignee();
            return new DeclaredResponse(
                    request.key().value(),
                    request.content().summary(),
                    new Status(request.status().name(), request.status().category()),
                    assignee == null ? null : assignee.displayName(),
                    incident.declaredBy().displayName(),
                    incident.declaredAt(),
                    ReviewResponse.of(incident.review()));
        }
    }

    private final MajorIncidentDesk desk;

    MajorIncidentController(MajorIncidentDesk desk) {
        this.desk = desk;
    }

    @GetMapping("/api/major-incidents")
    List<DeclaredResponse> latest(@AuthenticationPrincipal SignedInUser signedIn) {
        return desk.latest(signedIn.user()).stream().map(DeclaredResponse::of).toList();
    }

    @GetMapping("/api/requests/{key}/major-incident")
    OfRequest of(@PathVariable String key) {
        return new OfRequest(
                desk.of(RequestKey.parse(key)).map(IncidentResponse::of).orElse(null));
    }

    @PutMapping("/api/requests/{key}/major-incident")
    IncidentResponse declare(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        return IncidentResponse.of(desk.declare(RequestKey.parse(key), signedIn.user()));
    }

    @DeleteMapping("/api/requests/{key}/major-incident")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void withdraw(@PathVariable String key) {
        desk.withdraw(RequestKey.parse(key));
    }

    @PutMapping("/api/requests/{key}/major-incident/review")
    IncidentResponse review(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody ReviewBody body) {
        return IncidentResponse.of(
                desk.review(RequestKey.parse(key), new ReviewDraft(body.cause(), body.actions()), signedIn.user()));
    }
}

package com.example.backend.servicedesk.satisfaction.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.satisfaction.application.SatisfactionSurvey;
import jakarta.validation.Valid;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class SatisfactionController {

    private final SatisfactionSurvey survey;

    SatisfactionController(SatisfactionSurvey survey) {
        this.survey = survey;
    }

    @GetMapping("/api/requests/{key}/satisfaction")
    ResponseEntity<SatisfactionBody> satisfaction(
            @AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        return survey.of(signedIn.user(), RequestKey.parse(key))
                .map(SatisfactionBody::of)
                .map(ResponseEntity::ok)
                .orElseGet(() -> ResponseEntity.noContent().build());
    }

    @PutMapping("/api/requests/{key}/satisfaction")
    SatisfactionBody rate(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody RateRequest request) {
        return SatisfactionBody.of(
                survey.rate(signedIn.user(), RequestKey.parse(key), request.rating(), request.comment()));
    }
}

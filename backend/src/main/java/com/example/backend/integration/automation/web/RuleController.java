package com.example.backend.integration.automation.web;

import com.example.backend.integration.automation.application.RuleAdministration;
import com.example.backend.integration.automation.domain.RuleId;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import jakarta.validation.Valid;
import java.net.URI;
import java.util.List;
import java.util.UUID;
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
@RequestMapping("/api/support-desks/{key}/automation/rules")
class RuleController {

    private final RuleAdministration rules;

    RuleController(RuleAdministration rules) {
        this.rules = rules;
    }

    @GetMapping
    List<RuleResponse> list(@PathVariable String key) {
        return rules.list(new SupportDeskKey(key)).stream()
                .map(RuleResponse::of)
                .toList();
    }

    @PostMapping
    ResponseEntity<RuleResponse> create(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody RuleBody body) {
        RuleResponse created = RuleResponse.of(rules.create(new SupportDeskKey(key), body.toDraft(), signedIn.user()));
        return ResponseEntity.created(URI.create("/api/support-desks/" + key + "/automation/rules/" + created.id()))
                .body(created);
    }

    @PutMapping("/{id}")
    RuleResponse update(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @PathVariable UUID id,
            @Valid @RequestBody RuleBody body) {
        return RuleResponse.of(rules.update(new SupportDeskKey(key), new RuleId(id), body.toDraft(), signedIn.user()));
    }

    @DeleteMapping("/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key, @PathVariable UUID id) {
        rules.delete(new SupportDeskKey(key), new RuleId(id), signedIn.user());
    }

    @GetMapping("/{id}/runs")
    List<RunResponse> runs(@PathVariable String key, @PathVariable UUID id) {
        return rules.runs(new SupportDeskKey(key), new RuleId(id)).stream()
                .map(RunResponse::of)
                .toList();
    }
}

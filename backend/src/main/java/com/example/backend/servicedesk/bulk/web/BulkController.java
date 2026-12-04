package com.example.backend.servicedesk.bulk.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.servicedesk.bulk.application.BulkEditor;
import com.example.backend.servicedesk.request.domain.RequestKey;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class BulkController {

    private final BulkEditor editor;

    BulkController(BulkEditor editor) {
        this.editor = editor;
    }

    @PostMapping("/api/queue/bulk")
    Outcome apply(@AuthenticationPrincipal SignedInUser signedIn, @Valid @RequestBody BulkRequest request) {
        BulkEditor.Outcome outcome = editor.apply(
                signedIn.user(), request.requestKeys(), request.change().toChange());
        return new Outcome(keys(outcome.updated()), keys(outcome.skipped()));
    }

    private static List<String> keys(List<RequestKey> keys) {
        return keys.stream().map(RequestKey::value).toList();
    }

    record Outcome(List<String> updated, List<String> skipped) {}
}

package com.example.backend.servicedesk.request.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.servicedesk.request.application.RequestUpdates;
import java.time.Duration;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
class RequestUpdateController {

    static final Duration RECONNECT_AFTER = Duration.ofMinutes(5);

    private final RequestUpdates updates;

    RequestUpdateController(RequestUpdates updates) {
        this.updates = updates;
    }

    @GetMapping("/api/updates")
    SseEmitter updates(@AuthenticationPrincipal SignedInUser signedIn) {
        SseEmitter emitter = new SseEmitter(RECONNECT_AFTER.toMillis());
        emitter.onTimeout(emitter::complete);
        updates.watch(
                signedIn.user(),
                key -> emitter.send(SseEmitter.event().name("request-changed").data(key.value())));
        return emitter;
    }
}

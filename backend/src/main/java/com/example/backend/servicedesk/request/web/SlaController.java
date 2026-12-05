package com.example.backend.servicedesk.request.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.servicedesk.request.application.ServiceLevels;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class SlaController {

    private final ServiceLevels serviceLevels;

    SlaController(ServiceLevels serviceLevels) {
        this.serviceLevels = serviceLevels;
    }

    @GetMapping("/api/sla")
    List<SlaResponse> measure(@AuthenticationPrincipal SignedInUser signedIn, @RequestParam List<String> requests) {
        return serviceLevels
                .measure(
                        signedIn.user(),
                        requests.stream().map(RequestKey::parse).toList())
                .entrySet()
                .stream()
                .map(entry -> SlaResponse.of(entry.getKey(), entry.getValue()))
                .toList();
    }
}

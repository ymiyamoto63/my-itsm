package com.example.backend.servicedesk.onbehalf.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.domain.FieldId;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.servicedesk.onbehalf.application.BehalfRequests;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.net.URI;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
class BehalfRequestController {

    record CustomerResponse(UUID id, String displayName, String email) {

        static CustomerResponse of(User user) {
            return new CustomerResponse(
                    user.id().value(), user.displayName(), user.email().value());
        }
    }

    record BehalfBody(
            @NotNull UUID customerId,
            @NotNull UUID requestTypeId,
            @NotNull String summary,
            @NotNull String details,
            @NotNull Map<UUID, @NotNull String> answers) {

        Map<FieldId, String> values() {
            return answers.entrySet().stream()
                    .collect(Collectors.toMap(entry -> new FieldId(entry.getKey()), Map.Entry::getValue));
        }
    }

    record Created(String key) {}

    private final BehalfRequests requests;

    BehalfRequestController(BehalfRequests requests) {
        this.requests = requests;
    }

    @GetMapping("/api/customers")
    List<CustomerResponse> customers(
            @AuthenticationPrincipal SignedInUser signedIn, @RequestParam(defaultValue = "") String text) {
        return requests.findCustomers(signedIn.user(), text).stream()
                .map(CustomerResponse::of)
                .toList();
    }

    @PostMapping("/api/support-desks/{supportDeskKey}/requests/on-behalf")
    ResponseEntity<Created> submit(@PathVariable String supportDeskKey, @Valid @RequestBody BehalfBody body) {
        String key = requests.submit(
                        new UserId(body.customerId()),
                        new SupportDeskKey(supportDeskKey),
                        new RequestTypeId(body.requestTypeId()),
                        body.summary(),
                        body.details(),
                        body.values())
                .key()
                .value();
        return ResponseEntity.created(URI.create("/api/requests/" + key)).body(new Created(key));
    }
}

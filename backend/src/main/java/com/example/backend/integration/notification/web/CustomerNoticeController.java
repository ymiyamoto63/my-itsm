package com.example.backend.integration.notification.web;

import com.example.backend.integration.notification.application.CustomerNoticeSettings;
import com.example.backend.integration.notification.domain.CustomerEvent;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import jakarta.validation.Valid;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/services/{key}/customer-notices")
class CustomerNoticeController {

    private final CustomerNoticeSettings settings;

    CustomerNoticeController(CustomerNoticeSettings settings) {
        this.settings = settings;
    }

    @GetMapping
    List<CustomerNoticeResponse> list(@PathVariable String key) {
        return CustomerNoticeResponse.of(settings.of(new ItServiceKey(key)));
    }

    @PutMapping("/{event}")
    List<CustomerNoticeResponse> update(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @PathVariable CustomerEvent event,
            @Valid @RequestBody CustomerNoticeBody body) {
        return CustomerNoticeResponse.of(
                settings.update(new ItServiceKey(key), event, body.toTemplate(), signedIn.user()));
    }

    @DeleteMapping("/{event}")
    List<CustomerNoticeResponse> reset(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @PathVariable CustomerEvent event) {
        return CustomerNoticeResponse.of(settings.reset(new ItServiceKey(key), event, signedIn.user()));
    }
}

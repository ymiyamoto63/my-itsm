package com.example.backend.servicedesk.mailcopy.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.servicedesk.mailcopy.application.MailCopyRoster;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.shared.domain.InvalidInputException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class MailCopyController {

    private final MailCopyRoster roster;

    MailCopyController(MailCopyRoster roster) {
        this.roster = roster;
    }

    record MailCopyBody(@NotNull String email) {}

    @GetMapping("/api/requests/{key}/mail-copies")
    List<String> list(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        return addresses(roster.list(signedIn.user(), RequestKey.parse(key)));
    }

    @PostMapping("/api/requests/{key}/mail-copies")
    List<String> add(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody MailCopyBody body) {
        return addresses(roster.add(signedIn.user(), RequestKey.parse(key), emailOf(body.email())));
    }

    @DeleteMapping("/api/requests/{key}/mail-copies/{email}")
    List<String> remove(
            @AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key, @PathVariable String email) {
        return addresses(roster.remove(signedIn.user(), RequestKey.parse(key), emailOf(email)));
    }

    private static List<String> addresses(List<EmailAddress> emails) {
        return emails.stream().map(EmailAddress::value).toList();
    }

    private static EmailAddress emailOf(String raw) {
        return EmailAddress.parse(raw).orElseThrow(() -> new InvalidInputException("not an email address: " + raw));
    }
}

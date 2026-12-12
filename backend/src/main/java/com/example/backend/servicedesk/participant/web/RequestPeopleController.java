package com.example.backend.servicedesk.participant.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.servicedesk.participant.application.RequestPeople;
import com.example.backend.servicedesk.participant.application.RequestPerson;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.shared.domain.InvalidInputException;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class RequestPeopleController {

    private final RequestPeople people;

    RequestPeopleController(RequestPeople people) {
        this.people = people;
    }

    record PersonBody(@NotNull String email) {}

    record PersonResponse(@Nullable UUID id, String name, boolean account) {

        static PersonResponse of(RequestPerson person) {
            UserId account = person.account();
            return new PersonResponse(account == null ? null : account.value(), person.name(), account != null);
        }
    }

    @GetMapping("/api/requests/{key}/participants")
    List<PersonResponse> list(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        return responses(people.list(signedIn.user(), RequestKey.parse(key)));
    }

    @PostMapping("/api/requests/{key}/participants")
    List<PersonResponse> add(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody PersonBody body) {
        return responses(people.add(signedIn.user(), RequestKey.parse(key), emailOf(body.email())));
    }

    @DeleteMapping("/api/requests/{key}/participants/{userId}")
    List<PersonResponse> removeAccount(
            @AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key, @PathVariable UUID userId) {
        return responses(people.removeAccount(signedIn.user(), RequestKey.parse(key), new UserId(userId)));
    }

    @DeleteMapping("/api/requests/{key}/participants/emails/{email}")
    List<PersonResponse> removeAddress(
            @AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key, @PathVariable String email) {
        return responses(people.removeAddress(signedIn.user(), RequestKey.parse(key), emailOf(email)));
    }

    private static List<PersonResponse> responses(List<RequestPerson> list) {
        return list.stream().map(PersonResponse::of).toList();
    }

    private static EmailAddress emailOf(String raw) {
        return EmailAddress.parse(raw).orElseThrow(() -> new InvalidInputException("not an email address: " + raw));
    }
}

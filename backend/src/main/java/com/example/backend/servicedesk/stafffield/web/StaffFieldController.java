package com.example.backend.servicedesk.stafffield.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.supportdesk.domain.FieldKind;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.stafffield.application.StaffFieldBook;
import com.example.backend.servicedesk.stafffield.domain.StaffAnswer;
import com.example.backend.servicedesk.stafffield.domain.StaffField;
import com.example.backend.servicedesk.stafffield.domain.StaffFieldDraft;
import com.example.backend.servicedesk.stafffield.domain.StaffFieldId;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

@RestController
class StaffFieldController {

    record FieldBody(
            @Nullable UUID id,
            @NotNull String label,
            @NotNull FieldKind kind,
            @NotNull List<@NotNull String> options) {

        StaffFieldDraft toDraft() {
            return new StaffFieldDraft(id == null ? null : new StaffFieldId(id), label, kind, options);
        }
    }

    record FieldsBody(@NotNull List<@NotNull @Valid FieldBody> fields) {}

    record AnswerBody(@NotNull String value) {}

    record FieldResponse(UUID id, String label, FieldKind kind, List<String> options) {

        static FieldResponse of(StaffField field) {
            return new FieldResponse(field.id().value(), field.label(), field.kind(), field.options());
        }
    }

    record AnswerResponse(UUID id, String label, FieldKind kind, List<String> options, String value) {

        static AnswerResponse of(StaffAnswer answer) {
            StaffField field = answer.field();
            return new AnswerResponse(field.id().value(), field.label(), field.kind(), field.options(), answer.value());
        }
    }

    private final StaffFieldBook book;

    StaffFieldController(StaffFieldBook book) {
        this.book = book;
    }

    @GetMapping("/api/support-desks/{key}/staff-fields")
    List<FieldResponse> list(@PathVariable String key) {
        return book.list(new SupportDeskKey(key)).stream()
                .map(FieldResponse::of)
                .toList();
    }

    @PutMapping("/api/support-desks/{key}/staff-fields")
    List<FieldResponse> replace(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody FieldsBody body) {
        return book
                .replace(
                        new SupportDeskKey(key),
                        body.fields().stream().map(FieldBody::toDraft).toList(),
                        signedIn.user())
                .stream()
                .map(FieldResponse::of)
                .toList();
    }

    @GetMapping("/api/requests/{key}/staff-fields")
    List<AnswerResponse> answers(@PathVariable String key) {
        return book.forRequest(RequestKey.parse(key)).stream()
                .map(AnswerResponse::of)
                .toList();
    }

    @PutMapping("/api/requests/{key}/staff-fields/{id}")
    AnswerResponse answer(@PathVariable String key, @PathVariable UUID id, @Valid @RequestBody AnswerBody body) {
        return AnswerResponse.of(book.answer(RequestKey.parse(key), new StaffFieldId(id), body.value()));
    }
}

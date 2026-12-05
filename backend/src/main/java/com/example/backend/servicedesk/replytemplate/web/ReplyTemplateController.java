package com.example.backend.servicedesk.replytemplate.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.servicedesk.replytemplate.application.RenderedTemplate;
import com.example.backend.servicedesk.replytemplate.application.ReplyTemplateLibrary;
import com.example.backend.servicedesk.replytemplate.domain.ReplyTemplate;
import com.example.backend.servicedesk.replytemplate.domain.ReplyTemplateDraft;
import com.example.backend.servicedesk.replytemplate.domain.ReplyTemplateId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.util.List;
import java.util.UUID;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class ReplyTemplateController {

    record TemplateBody(@NotNull String name, @NotNull String body) {

        ReplyTemplateDraft toDraft() {
            return new ReplyTemplateDraft(name, body);
        }
    }

    record TemplateResponse(UUID id, String name, String body) {

        static TemplateResponse of(ReplyTemplate template) {
            return new TemplateResponse(
                    template.id().value(),
                    template.draft().name(),
                    template.draft().body());
        }

        static TemplateResponse of(RenderedTemplate template) {
            return new TemplateResponse(template.id().value(), template.name(), template.body());
        }
    }

    private final ReplyTemplateLibrary library;

    ReplyTemplateController(ReplyTemplateLibrary library) {
        this.library = library;
    }

    @GetMapping("/api/support-desks/{key}/reply-templates")
    List<TemplateResponse> list(@PathVariable String key) {
        return library.list(new SupportDeskKey(key)).stream()
                .map(TemplateResponse::of)
                .toList();
    }

    @PostMapping("/api/support-desks/{key}/reply-templates")
    @ResponseStatus(HttpStatus.CREATED)
    TemplateResponse create(@PathVariable String key, @Valid @RequestBody TemplateBody body) {
        return TemplateResponse.of(library.create(new SupportDeskKey(key), body.toDraft()));
    }

    @PutMapping("/api/support-desks/{key}/reply-templates/{id}")
    TemplateResponse change(@PathVariable String key, @PathVariable UUID id, @Valid @RequestBody TemplateBody body) {
        return TemplateResponse.of(library.change(new SupportDeskKey(key), new ReplyTemplateId(id), body.toDraft()));
    }

    @DeleteMapping("/api/support-desks/{key}/reply-templates/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void delete(@PathVariable String key, @PathVariable UUID id) {
        library.delete(new SupportDeskKey(key), new ReplyTemplateId(id));
    }

    @GetMapping("/api/requests/{key}/reply-templates")
    List<TemplateResponse> forRequest(@AuthenticationPrincipal SignedInUser signedIn, @PathVariable String key) {
        return library.forRequest(signedIn.user(), RequestKey.parse(key)).stream()
                .map(TemplateResponse::of)
                .toList();
    }
}

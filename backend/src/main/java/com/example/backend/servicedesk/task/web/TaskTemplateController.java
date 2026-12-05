package com.example.backend.servicedesk.task.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.platform.team.domain.TeamId;
import com.example.backend.servicedesk.task.application.TaskTemplateBook;
import com.example.backend.servicedesk.task.domain.TaskTemplate;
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
class TaskTemplateController {

    record TemplateBody(@NotNull String title, @Nullable UUID teamId) {

        TaskTemplate toTemplate() {
            return new TaskTemplate(title, teamId == null ? null : new TeamId(teamId));
        }
    }

    record TemplatesBody(@NotNull List<@Valid @NotNull TemplateBody> tasks) {}

    record TemplateResponse(String title, @Nullable UUID teamId) {

        static List<TemplateResponse> of(List<TaskTemplate> templates) {
            return templates.stream()
                    .map(template -> {
                        TeamId team = template.team();
                        return new TemplateResponse(template.title(), team == null ? null : team.value());
                    })
                    .toList();
        }
    }

    private final TaskTemplateBook book;

    TaskTemplateController(TaskTemplateBook book) {
        this.book = book;
    }

    @GetMapping("/api/support-desks/{key}/request-types/{typeId}/tasks")
    List<TemplateResponse> list(@PathVariable String key, @PathVariable UUID typeId) {
        return TemplateResponse.of(book.templatesOf(new SupportDeskKey(key), new RequestTypeId(typeId)));
    }

    @PutMapping("/api/support-desks/{key}/request-types/{typeId}/tasks")
    List<TemplateResponse> save(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @PathVariable UUID typeId,
            @Valid @RequestBody TemplatesBody body) {
        return TemplateResponse.of(book.save(
                signedIn.user(),
                new SupportDeskKey(key),
                new RequestTypeId(typeId),
                body.tasks().stream().map(TemplateBody::toTemplate).toList()));
    }
}

package com.example.backend.servicedesk.task.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.team.domain.TeamId;
import com.example.backend.platform.team.domain.TeamRef;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.task.application.TaskBoard;
import com.example.backend.servicedesk.task.domain.RequestTask;
import com.example.backend.servicedesk.task.domain.TaskDraft;
import com.example.backend.servicedesk.task.domain.TaskEntry;
import com.example.backend.servicedesk.task.domain.TaskId;
import com.example.backend.servicedesk.task.domain.TaskStatus;
import com.example.backend.servicedesk.task.domain.TaskView;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

@RestController
class TaskController {

    record NewTaskBody(
            @NotNull String title,
            @Nullable UUID teamId,
            @Nullable UUID assigneeId) {

        TaskDraft toDraft() {
            return draft(title, teamId, assigneeId);
        }
    }

    record TaskBody(
            @NotNull String title,
            @Nullable UUID teamId,
            @Nullable UUID assigneeId,
            @NotNull TaskStatus status) {

        TaskDraft toDraft() {
            return draft(title, teamId, assigneeId);
        }
    }

    record Person(UUID id, String displayName) {

        static Person of(Participant participant) {
            return new Person(participant.id().value(), participant.displayName());
        }

        static @Nullable Person ofOptional(@Nullable Participant participant) {
            return participant == null ? null : of(participant);
        }
    }

    record Team(UUID id, String name) {

        static @Nullable Team of(@Nullable TeamRef team) {
            return team == null ? null : new Team(team.id().value(), team.name());
        }
    }

    record TaskResponse(
            UUID id,
            String title,
            @Nullable Team team,
            @Nullable Person assignee,
            TaskStatus status,
            @Nullable Person createdBy,
            Instant createdAt,
            @Nullable Instant completedAt) {

        static TaskResponse of(RequestTask task) {
            return new TaskResponse(
                    task.id().value(),
                    task.title(),
                    Team.of(task.team()),
                    Person.ofOptional(task.assignee()),
                    task.status(),
                    Person.ofOptional(task.createdBy()),
                    task.createdAt(),
                    task.completedAt());
        }
    }

    record EntryResponse(TaskResponse task, String requestKey, String requestSummary) {

        static EntryResponse of(TaskEntry entry) {
            return new EntryResponse(
                    TaskResponse.of(entry.task()), entry.request().value(), entry.summary());
        }
    }

    private final TaskBoard board;

    TaskController(TaskBoard board) {
        this.board = board;
    }

    @GetMapping("/api/requests/{key}/tasks")
    List<TaskResponse> list(@PathVariable String key) {
        return board.tasksOf(RequestKey.parse(key)).stream()
                .map(TaskResponse::of)
                .toList();
    }

    @GetMapping("/api/tasks")
    List<EntryResponse> listed(@AuthenticationPrincipal SignedInUser signedIn, @RequestParam TaskView view) {
        return board.listFor(signedIn.user(), view).stream()
                .map(EntryResponse::of)
                .toList();
    }

    @PostMapping("/api/requests/{key}/tasks")
    @ResponseStatus(HttpStatus.CREATED)
    TaskResponse add(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @Valid @RequestBody NewTaskBody body) {
        return TaskResponse.of(board.add(signedIn.user(), RequestKey.parse(key), body.toDraft()));
    }

    @PutMapping("/api/requests/{key}/tasks/{id}")
    TaskResponse change(
            @AuthenticationPrincipal SignedInUser signedIn,
            @PathVariable String key,
            @PathVariable UUID id,
            @Valid @RequestBody TaskBody body) {
        return TaskResponse.of(
                board.change(signedIn.user(), RequestKey.parse(key), new TaskId(id), body.toDraft(), body.status()));
    }

    @DeleteMapping("/api/requests/{key}/tasks/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    void remove(@PathVariable String key, @PathVariable UUID id) {
        board.remove(RequestKey.parse(key), new TaskId(id));
    }

    private static TaskDraft draft(String title, @Nullable UUID teamId, @Nullable UUID assigneeId) {
        return new TaskDraft(
                title, teamId == null ? null : new TeamId(teamId), assigneeId == null ? null : new UserId(assigneeId));
    }
}

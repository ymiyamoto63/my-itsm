package com.example.backend.integration.assistant.web;

import com.example.backend.integration.assistant.application.AssistantReplies;
import com.example.backend.integration.assistant.application.AssistantSettings;
import com.example.backend.integration.assistant.application.AssistantStatus;
import com.example.backend.integration.assistant.domain.AssistantQuestion;
import com.example.backend.integration.assistant.domain.Citation;
import com.example.backend.integration.assistant.domain.ConversationTurn;
import com.example.backend.integration.assistant.domain.Proposal;
import com.example.backend.integration.assistant.domain.ScreenContext;
import com.example.backend.platform.identity.application.AttemptLimits;
import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.identity.domain.AttemptKind;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;
import java.io.IOException;
import java.time.Duration;
import java.util.List;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.MediaType;
import org.springframework.security.concurrent.DelegatingSecurityContextRunnable;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;
import org.springframework.web.servlet.mvc.method.annotation.SseEmitter;

@RestController
class AssistantController {

    static final Duration ANSWER_TIMEOUT = Duration.ofMinutes(3);
    private static final int MAX_TURNS = 100;
    private static final Logger LOG = LoggerFactory.getLogger(AssistantController.class);

    record Setting(boolean enabled) {}

    record Turn(
            @NotNull ConversationTurn.Speaker from, @NotNull String text) {}

    record Context(
            @NotNull ScreenContext.Kind kind,
            @NotNull String key,
            @Nullable String itService) {}

    record Question(
            @NotNull @Size(max = MAX_TURNS) List<@NotNull @Valid Turn> history,
            @NotNull String text,
            @Nullable @Valid Context context) {}

    record TextDelta(String text) {}

    sealed interface ProposalJson {

        static ProposalJson of(Proposal proposal) {
            return switch (proposal) {
                case Proposal.NewRequest request ->
                    new NewRequestJson(
                            "REQUEST",
                            request.itService().value(),
                            request.itServiceName(),
                            request.requestType().value(),
                            request.requestTypeName(),
                            request.content().summary(),
                            request.content().details(),
                            request.content().answers().stream()
                                    .map(answer ->
                                            new AnswerJson(answer.fieldId().value(), answer.label(), answer.value()))
                                    .toList());
                case Proposal.Reply reply ->
                    new ReplyJson(
                            "REPLY",
                            reply.request().value(),
                            reply.summary(),
                            reply.body(),
                            reply.internal(),
                            reply.asStaff());
            };
        }
    }

    record NewRequestJson(
            String kind,
            String itService,
            String itServiceName,
            UUID requestTypeId,
            String requestTypeName,
            String summary,
            String details,
            List<AnswerJson> answers)
            implements ProposalJson {}

    record AnswerJson(UUID fieldId, String label, String value) {}

    record ReplyJson(String kind, String key, String summary, String body, boolean internal, boolean asStaff)
            implements ProposalJson {}

    private final AssistantSettings settings;
    private final AssistantReplies replies;
    private final AttemptLimits limits;

    AssistantController(AssistantSettings settings, AssistantReplies replies, AttemptLimits limits) {
        this.settings = settings;
        this.replies = replies;
        this.limits = limits;
    }

    @GetMapping("/api/assistant")
    AssistantStatus status() {
        return settings.status();
    }

    @PutMapping("/api/settings/assistant")
    AssistantStatus set(@AuthenticationPrincipal SignedInUser signedIn, @RequestBody Setting body) {
        return settings.set(body.enabled(), signedIn.user());
    }

    @PostMapping(value = "/api/assistant/replies", produces = MediaType.TEXT_EVENT_STREAM_VALUE)
    SseEmitter reply(
            @AuthenticationPrincipal SignedInUser signedIn,
            @Valid @RequestBody Question body,
            HttpServletRequest request) {
        Context context = body.context();
        AssistantReplies.Conversation conversation = replies.prepare(
                signedIn.user(),
                new AssistantQuestion(
                        body.history().stream()
                                .map(turn -> new ConversationTurn(turn.from(), turn.text()))
                                .toList(),
                        body.text(),
                        context == null
                                ? null
                                : new ScreenContext(context.kind(), context.key(), context.itService())));
        limits.admit(
                AttemptKind.ASSISTANT_QUESTION, signedIn.user().id().value().toString(), request.getRemoteAddr());
        SseEmitter emitter = new SseEmitter(ANSWER_TIMEOUT.toMillis());
        Thread.startVirtualThread(DelegatingSecurityContextRunnable.create(() -> answer(conversation, emitter), null));
        return emitter;
    }

    private void answer(AssistantReplies.Conversation conversation, SseEmitter emitter) {
        try {
            replies.answer(conversation, new AssistantReplies.ReplyListener() {
                @Override
                public void text(String delta) {
                    send(
                            emitter,
                            SseEmitter.event().name("text").data(new TextDelta(delta), MediaType.APPLICATION_JSON));
                }

                @Override
                public void proposed(List<Proposal> proposals) {
                    send(
                            emitter,
                            SseEmitter.event()
                                    .name("proposals")
                                    .data(
                                            proposals.stream()
                                                    .map(ProposalJson::of)
                                                    .toList(),
                                            MediaType.APPLICATION_JSON));
                }

                @Override
                public void cited(List<Citation> citations) {
                    send(emitter, SseEmitter.event().name("citations").data(citations, MediaType.APPLICATION_JSON));
                }

                @Override
                public void notConnected() {
                    send(emitter, SseEmitter.event().name("not-connected").data(""));
                }
            });
            send(emitter, SseEmitter.event().name("done").data(""));
            emitter.complete();
        } catch (RuntimeException failure) {
            LOG.info("the assistant could not answer: {}", failure.getMessage());
            try {
                emitter.send(SseEmitter.event().name("failed").data(""));
            } catch (IOException | IllegalStateException gone) {
                LOG.debug("the asker left before the failure was sent", gone);
            }
            emitter.complete();
        }
    }

    private static void send(SseEmitter emitter, SseEmitter.SseEventBuilder event) {
        try {
            emitter.send(event);
        } catch (IOException gone) {
            throw new AskerLeftException(gone);
        }
    }

    static final class AskerLeftException extends RuntimeException {

        AskerLeftException(IOException cause) {
            super("the asker left", cause);
        }
    }
}

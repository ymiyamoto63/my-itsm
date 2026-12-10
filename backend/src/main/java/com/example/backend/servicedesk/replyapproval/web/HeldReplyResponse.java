package com.example.backend.servicedesk.replyapproval.web;

import com.example.backend.servicedesk.replyapproval.domain.HeldReply;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import java.time.Instant;
import java.util.UUID;
import org.jspecify.annotations.Nullable;

record HeldReplyResponse(
        String requestKey,
        String summary,
        UUID id,
        @Nullable String author,
        String body,
        Instant at) {

    static HeldReplyResponse of(HeldReply held) {
        return new HeldReplyResponse(
                held.request().key().value(),
                held.request().content().summary(),
                held.reply().id().value(),
                held.reply()
                        .actor()
                        .person()
                        .map(person -> person.displayName())
                        .orElse(null),
                held.reply().change() instanceof ActivityChange.Commented comment ? comment.body() : "",
                held.reply().at());
    }
}

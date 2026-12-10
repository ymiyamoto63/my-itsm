package com.example.backend.servicedesk.request.web;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.servicedesk.request.domain.HeldReply;

record HeldReplyResponse(String requestKey, String summary, ActivityResponse reply) {

    static HeldReplyResponse of(HeldReply held, User viewer) {
        return new HeldReplyResponse(
                held.request().key().value(),
                held.request().content().summary(),
                ActivityResponse.of(held.reply(), viewer));
    }
}

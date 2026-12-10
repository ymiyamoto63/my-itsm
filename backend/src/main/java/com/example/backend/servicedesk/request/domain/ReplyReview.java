package com.example.backend.servicedesk.request.domain;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import org.jspecify.annotations.Nullable;

public record ReplyReview(
        State state,
        @Nullable Participant reviewer,
        @Nullable String declineReason) {

    public enum State {
        PENDING,
        APPROVED,
        DECLINED
    }

    public static final ReplyReview PENDING = new ReplyReview(State.PENDING, null, null);

    public ReplyReview {
        if ((reviewer == null) != (state == State.PENDING)) {
            throw new InvalidInputException("only a decided review has a reviewer");
        }
        if ((declineReason == null) == (state == State.DECLINED)) {
            throw new InvalidInputException("only a declined reply has a reason");
        }
        if (declineReason != null) {
            declineReason = Text.required(declineReason, "decline reason", 1000);
        }
    }

    public static ReplyReview approvedBy(Participant reviewer) {
        return new ReplyReview(State.APPROVED, reviewer, null);
    }

    public static ReplyReview declinedBy(Participant reviewer, String reason) {
        return new ReplyReview(State.DECLINED, reviewer, reason);
    }

    public boolean holdsBack() {
        return state != State.APPROVED;
    }
}

package com.example.backend.servicedesk.request.domain;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.example.backend.Requirement;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.InvalidInputException;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.Test;

class ReplyReviewTest {

    private static final Participant REVIEWER = new Participant(new UserId(UUID.randomUUID()), "確かめる人");

    @Test
    @Requirement(id = "R69-0-64")
    void aHeldReplyStaysFromTheCustomerUntilApproved() {
        ActivityChange.Commented held = new ActivityChange.Commented("回答", false).heldForApproval();

        assertThat(held.visibleToCustomer()).isFalse();
        assertThat(held.awaitsApproval()).isTrue();
        assertThat(withReview(held, ReplyReview.declinedBy(REVIEWER, "理由")).visibleToCustomer())
                .isFalse();
        assertThat(withReview(held, ReplyReview.approvedBy(REVIEWER)).visibleToCustomer())
                .isTrue();
        assertThat(withReview(held, ReplyReview.approvedBy(REVIEWER)).awaitsApproval())
                .isFalse();
        assertThat(held.removed().awaitsApproval()).isFalse();
        assertThat(held.removed().visibleToCustomer()).isFalse();
    }

    @Test
    @Requirement(id = "R69-0-65")
    void editingADeclinedReplyAsksAgainButAnApprovedOneStaysAsSent() {
        ActivityChange.Commented declined =
                withReview(new ActivityChange.Commented("回答", false), ReplyReview.declinedBy(REVIEWER, "理由"));

        assertThat(declined.edited("直した", Instant.EPOCH).review()).isEqualTo(ReplyReview.PENDING);
        assertThat(new ActivityChange.Commented("回答", false)
                        .edited("直した", Instant.EPOCH)
                        .review())
                .isNull();
        ActivityChange.Commented approved =
                withReview(new ActivityChange.Commented("回答", false), ReplyReview.approvedBy(REVIEWER));
        assertThatThrownBy(() -> approved.edited("直した", Instant.EPOCH)).isInstanceOf(ConflictException.class);
    }

    @Test
    @Requirement(id = "R69-0-67")
    void onlyRepliesToTheCustomerAreReviewedAndOnlyDecisionsHaveAReviewer() {
        assertThatThrownBy(() -> new ActivityChange.Commented("メモ", true).heldForApproval())
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new ReplyReview(ReplyReview.State.PENDING, REVIEWER, null))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new ReplyReview(ReplyReview.State.APPROVED, null, null))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new ReplyReview(ReplyReview.State.APPROVED, REVIEWER, "理由"))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> new ReplyReview(ReplyReview.State.DECLINED, REVIEWER, null))
                .isInstanceOf(InvalidInputException.class);
        assertThatThrownBy(() -> ReplyReview.declinedBy(REVIEWER, "  ")).isInstanceOf(InvalidInputException.class);
        assertThat(ReplyReview.declinedBy(REVIEWER, " 理由 ").declineReason()).isEqualTo("理由");
    }

    private static ActivityChange.Commented withReview(ActivityChange.Commented comment, ReplyReview review) {
        return new ActivityChange.Commented(
                comment.body(), comment.internal(), List.of(), List.of(), null, false, review);
    }
}

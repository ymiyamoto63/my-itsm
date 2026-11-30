package com.example.backend.request.domain;

import com.example.backend.identity.domain.Participant;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import com.example.backend.workflow.domain.StatusLabel;
import java.util.List;
import org.jspecify.annotations.Nullable;

public sealed interface ActivityChange {

    boolean visibleToCustomer();

    record StatusChanged(StatusLabel from, StatusLabel to) implements ActivityChange {
        @Override
        public boolean visibleToCustomer() {
            return true;
        }
    }

    record AssigneeChanged(
            @Nullable Participant from, @Nullable Participant to) implements ActivityChange {
        @Override
        public boolean visibleToCustomer() {
            return false;
        }
    }

    record LabelsChanged(Labels from, Labels to) implements ActivityChange {
        @Override
        public boolean visibleToCustomer() {
            return false;
        }
    }

    record PriorityChanged(Priority from, Priority to) implements ActivityChange {
        @Override
        public boolean visibleToCustomer() {
            return false;
        }
    }

    record Commented(String body, boolean internal, List<Attachment> attachments) implements ActivityChange {

        public Commented {
            attachments = List.copyOf(attachments);
            if (attachments.size() > Attachment.MAX_PER_COMMENT) {
                throw new InvalidInputException(
                        "a comment can have at most " + Attachment.MAX_PER_COMMENT + " attachments");
            }
            body = attachments.isEmpty()
                    ? Text.required(body, "comment", 10_000)
                    : Text.optional(body, "comment", 10_000);
        }

        public Commented(String body, boolean internal) {
            this(body, internal, List.of());
        }

        @Override
        public boolean visibleToCustomer() {
            return !internal;
        }
    }

    record ProblemLinked(
            @Nullable RequestKey from, @Nullable RequestKey to) implements ActivityChange {
        @Override
        public boolean visibleToCustomer() {
            return false;
        }
    }

    record ChangePlanned(ChangeRisk risk) implements ActivityChange {
        @Override
        public boolean visibleToCustomer() {
            return false;
        }
    }

    record ApprovalDecided(ApprovalDecision decision) implements ActivityChange {
        @Override
        public boolean visibleToCustomer() {
            return true;
        }
    }
}

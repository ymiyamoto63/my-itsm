package com.example.backend.request.domain;

import com.example.backend.shared.domain.Text;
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

    record PriorityChanged(Priority from, Priority to) implements ActivityChange {
        @Override
        public boolean visibleToCustomer() {
            return false;
        }
    }

    record Commented(String body, boolean internal) implements ActivityChange {

        public Commented {
            body = Text.required(body, "comment", 10_000);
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

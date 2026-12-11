package com.example.backend.servicedesk.request.domain;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.domain.Text;
import java.util.Optional;

public sealed interface Actor {

    Optional<Participant> person();

    boolean isStaff();

    record Person(Participant participant, boolean staff) implements Actor {
        @Override
        public Optional<Participant> person() {
            return Optional.of(participant);
        }

        @Override
        public boolean isStaff() {
            return staff;
        }
    }

    record Rule(String name) implements Actor {

        public Rule {
            name = Text.required(name, "rule name", 100);
        }

        @Override
        public Optional<Participant> person() {
            return Optional.empty();
        }

        @Override
        public boolean isStaff() {
            return false;
        }
    }

    record MailCopy(EmailAddress address) implements Actor {
        @Override
        public Optional<Participant> person() {
            return Optional.empty();
        }

        @Override
        public boolean isStaff() {
            return false;
        }
    }

    static Actor of(User user) {
        return new Person(Participant.of(user), user.role().isStaff());
    }

    default boolean is(Participant participant) {
        return person().filter(participant::equals).isPresent();
    }
}

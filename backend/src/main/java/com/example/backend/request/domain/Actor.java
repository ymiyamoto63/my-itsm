package com.example.backend.request.domain;

import com.example.backend.identity.domain.Participant;
import com.example.backend.identity.domain.User;
import com.example.backend.shared.domain.Text;
import java.util.Optional;

public sealed interface Actor {

    Optional<Participant> person();

    record Person(Participant participant) implements Actor {
        @Override
        public Optional<Participant> person() {
            return Optional.of(participant);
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
    }

    static Actor of(User user) {
        return new Person(Participant.of(user));
    }

    default boolean is(Participant participant) {
        return person().filter(participant::equals).isPresent();
    }
}

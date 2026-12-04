package com.example.backend.platform.team.domain;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;
import org.jspecify.annotations.Nullable;

public record Rotation(
        AssignmentMethod method,
        List<Participant> candidates,
        @Nullable UserId lastAssigned) {

    public Rotation {
        candidates = List.copyOf(candidates);
    }

    public Optional<Participant> next(Workload workload, Predicate<UserId> eligible) {
        return method.pick(
                candidates.stream()
                        .filter(candidate -> eligible.test(candidate.id()))
                        .toList(),
                lastAssigned,
                workload);
    }
}

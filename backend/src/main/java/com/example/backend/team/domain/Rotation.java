package com.example.backend.team.domain;

import com.example.backend.identity.domain.Participant;
import com.example.backend.identity.domain.UserId;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public record Rotation(
        AssignmentMethod method,
        List<Participant> candidates,
        @Nullable UserId lastAssigned) {

    public Rotation {
        candidates = List.copyOf(candidates);
    }

    public Optional<Participant> next(Workload workload) {
        return method.pick(candidates, lastAssigned, workload);
    }
}

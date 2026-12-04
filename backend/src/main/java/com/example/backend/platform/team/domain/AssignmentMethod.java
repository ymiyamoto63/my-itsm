package com.example.backend.platform.team.domain;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.jspecify.annotations.Nullable;

public enum AssignmentMethod {
    MANUAL,
    ROUND_ROBIN,
    FEWEST_OPEN;

    public Optional<Participant> pick(List<Participant> candidates, @Nullable UserId lastAssigned, Workload workload) {
        List<Participant> turn = inTurn(candidates, lastAssigned);
        return switch (this) {
            case MANUAL -> Optional.empty();
            case ROUND_ROBIN -> turn.stream().findFirst();
            case FEWEST_OPEN -> {
                Map<UserId, Integer> open =
                        workload.openRequests(turn.stream().map(Participant::id).collect(Collectors.toSet()));
                yield turn.stream().min(Comparator.comparingInt(person -> open.getOrDefault(person.id(), 0)));
            }
        };
    }

    private static List<Participant> inTurn(List<Participant> candidates, @Nullable UserId lastAssigned) {
        int next = IntStream.range(0, candidates.size())
                        .filter(index -> candidates.get(index).id().equals(lastAssigned))
                        .findFirst()
                        .orElse(-1)
                + 1;
        return IntStream.range(0, candidates.size())
                .mapToObj(offset -> candidates.get((next + offset) % candidates.size()))
                .toList();
    }
}

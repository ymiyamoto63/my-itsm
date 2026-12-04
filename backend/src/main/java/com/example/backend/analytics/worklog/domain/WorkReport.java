package com.example.backend.analytics.worklog.domain;

import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.util.List;

public record WorkReport(List<PersonTotal> people, List<RequestTotal> requests) {

    public record PersonTotal(Participant person, int minutes, int entries) {}

    public record RequestTotal(RequestKey key, String summary, int minutes) {}

    public WorkReport {
        people = List.copyOf(people);
        requests = List.copyOf(requests);
    }

    public int totalMinutes() {
        return people.stream().mapToInt(PersonTotal::minutes).sum();
    }
}

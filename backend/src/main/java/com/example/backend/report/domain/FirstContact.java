package com.example.backend.report.domain;

import com.example.backend.request.domain.Activity;
import com.example.backend.request.domain.ActivityChange;
import com.example.backend.request.domain.RequestId;
import com.example.backend.request.domain.ServiceRequest;
import java.util.List;
import java.util.Map;

public record FirstContact(int resolved, int resolvedAtFirstContact) {

    static final int MOST_REPLIES = 1;

    public static FirstContact of(List<ServiceRequest> created, Map<RequestId, List<Activity>> histories) {
        List<ServiceRequest> resolved = created.stream()
                .filter(request -> !request.status().category().isOpen())
                .toList();
        int atFirstContact = (int) resolved.stream()
                .filter(request -> isFirstContact(request, histories.getOrDefault(request.id(), List.of())))
                .count();
        return new FirstContact(resolved.size(), atFirstContact);
    }

    private static boolean isFirstContact(ServiceRequest request, List<Activity> history) {
        long replies = history.stream()
                .filter(activity -> activity.change() instanceof ActivityChange.Commented comment
                        && !comment.internal()
                        && activity.actor()
                                .person()
                                .filter(person -> !person.equals(request.reporter()))
                                .isPresent())
                .count();
        boolean reopened = history.stream()
                .anyMatch(activity -> activity.change() instanceof ActivityChange.StatusChanged change
                        && !change.from().category().isOpen()
                        && change.to().category().isOpen());
        return replies <= MOST_REPLIES && !reopened;
    }
}

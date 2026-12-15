package com.example.backend.servicedesk.request.web;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.servicedesk.request.domain.CustomerRequestPage;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

record MyRequestsResponse(List<RequestResponse> requests, Counts counts) {

    record Counts(int mine, int organization, int all, int open, int done, List<GroupCount> groups) {}

    record GroupCount(UUID id, int requests) {}

    static MyRequestsResponse of(CustomerRequestPage page, User viewer) {
        CustomerRequestPage.Counts counts = page.counts();
        return new MyRequestsResponse(
                page.requests().stream()
                        .map(request -> RequestResponse.of(request, viewer))
                        .toList(),
                new Counts(
                        counts.mine(),
                        counts.organization(),
                        counts.all(),
                        counts.open(),
                        counts.done(),
                        counts.groups().entrySet().stream()
                                .map(group -> new GroupCount(group.getKey(), group.getValue()))
                                .sorted(Comparator.comparing(GroupCount::id))
                                .toList()));
    }
}

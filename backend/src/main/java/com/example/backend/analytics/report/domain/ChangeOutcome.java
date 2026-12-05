package com.example.backend.analytics.report.domain;

import com.example.backend.itsm.change.domain.ChangeResult;
import com.example.backend.platform.supportdesk.domain.WorkCategory;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import java.util.List;
import java.util.Map;
import java.util.Optional;

public record ChangeOutcome(int changes, int succeeded, int partlySucceeded, int failed) {

    public static ChangeOutcome of(List<ServiceRequest> created, Map<RequestId, ChangeResult> results) {
        List<ServiceRequest> changes = created.stream()
                .filter(request -> request.workCategory() == WorkCategory.CHANGE)
                .toList();
        List<ChangeResult> reviewed = changes.stream()
                .flatMap(change -> Optional.ofNullable(results.get(change.id())).stream())
                .toList();
        return new ChangeOutcome(
                changes.size(),
                count(reviewed, ChangeResult.SUCCESS),
                count(reviewed, ChangeResult.PARTIAL),
                count(reviewed, ChangeResult.FAILED));
    }

    private static int count(List<ChangeResult> reviewed, ChangeResult result) {
        return (int) reviewed.stream().filter(each -> each == result).count();
    }
}

package com.example.backend.link.web;

import com.example.backend.link.domain.LinkKind;
import com.example.backend.link.domain.RequestLink;
import com.example.backend.workflow.domain.StatusCategory;
import com.example.backend.workflow.domain.WorkflowStatus;
import java.util.List;
import java.util.UUID;

record RequestLinkResponse(
        UUID id, LinkKind kind, RequestLink.Direction direction, String key, String summary, Status status) {

    record Status(UUID id, String name, StatusCategory category) {

        static Status of(WorkflowStatus status) {
            return new Status(status.id().value(), status.name(), status.category());
        }
    }

    static List<RequestLinkResponse> of(List<RequestLink> links) {
        return links.stream()
                .map(link -> new RequestLinkResponse(
                        link.id().value(),
                        link.kind(),
                        link.direction(),
                        link.other().key().value(),
                        link.other().summary(),
                        Status.of(link.other().status())))
                .toList();
    }
}

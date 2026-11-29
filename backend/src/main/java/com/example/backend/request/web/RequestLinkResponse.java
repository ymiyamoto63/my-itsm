package com.example.backend.request.web;

import com.example.backend.request.domain.LinkKind;
import com.example.backend.request.domain.RequestLink;
import java.util.List;
import java.util.UUID;

record RequestLinkResponse(
        UUID id, LinkKind kind, RequestLink.Direction direction, String key, String summary, StatusResponse status) {

    static List<RequestLinkResponse> of(List<RequestLink> links) {
        return links.stream()
                .map(link -> new RequestLinkResponse(
                        link.id().value(),
                        link.kind(),
                        link.direction(),
                        link.other().key().value(),
                        link.other().summary(),
                        StatusResponse.of(link.other().status())))
                .toList();
    }
}

package com.example.backend.servicedesk.link.application;

import com.example.backend.servicedesk.link.domain.LinkKind;
import com.example.backend.servicedesk.link.domain.RequestLink;
import com.example.backend.servicedesk.link.domain.RequestLinkId;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.util.Collection;
import java.util.List;
import java.util.Map;

public interface RequestLinks {

    List<RequestLink> findFor(RequestId request);

    Map<RequestKey, RequestKey> targetsOf(Collection<RequestId> from, LinkKind kind);

    boolean linked(RequestId from, RequestId to);

    void add(RequestId from, RequestId to, LinkKind kind);

    void removeFrom(RequestId from, LinkKind kind);

    boolean remove(RequestId request, RequestLinkId link);

    void removeUnfitting(RequestId request);
}

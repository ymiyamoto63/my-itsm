package com.example.backend.servicedesk.link.application;

import com.example.backend.servicedesk.link.domain.LinkKind;
import com.example.backend.servicedesk.link.domain.RequestLink;
import com.example.backend.servicedesk.link.domain.RequestLinkId;
import com.example.backend.servicedesk.request.domain.RequestId;
import java.util.List;

public interface RequestLinks {

    List<RequestLink> findFor(RequestId request);

    boolean linked(RequestId from, RequestId to);

    void add(RequestId from, RequestId to, LinkKind kind);

    boolean remove(RequestId request, RequestLinkId link);
}

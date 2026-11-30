package com.example.backend.link.application;

import com.example.backend.link.domain.LinkKind;
import com.example.backend.link.domain.RequestLink;
import com.example.backend.link.domain.RequestLinkId;
import com.example.backend.request.domain.RequestId;
import java.util.List;

public interface RequestLinks {

    List<RequestLink> findFor(RequestId request);

    boolean linked(RequestId from, RequestId to);

    void add(RequestId from, RequestId to, LinkKind kind);

    boolean remove(RequestId request, RequestLinkId link);
}

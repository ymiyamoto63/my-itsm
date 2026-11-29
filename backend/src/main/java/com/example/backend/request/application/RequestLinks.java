package com.example.backend.request.application;

import com.example.backend.request.domain.LinkKind;
import com.example.backend.request.domain.RequestId;
import com.example.backend.request.domain.RequestLink;
import com.example.backend.request.domain.RequestLinkId;
import java.util.List;

public interface RequestLinks {

    List<RequestLink> findFor(RequestId request);

    boolean linked(RequestId from, RequestId to);

    void add(RequestId from, RequestId to, LinkKind kind);

    boolean remove(RequestId request, RequestLinkId link);
}

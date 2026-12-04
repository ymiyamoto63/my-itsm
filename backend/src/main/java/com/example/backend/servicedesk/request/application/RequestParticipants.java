package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.servicedesk.request.domain.RequestId;

public interface RequestParticipants {

    void add(RequestId request, UserId participant);

    void remove(RequestId request, UserId participant);
}

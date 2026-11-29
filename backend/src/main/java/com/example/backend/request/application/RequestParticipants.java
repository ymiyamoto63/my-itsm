package com.example.backend.request.application;

import com.example.backend.identity.domain.UserId;
import com.example.backend.request.domain.RequestId;

public interface RequestParticipants {

    void add(RequestId request, UserId participant);

    void remove(RequestId request, UserId participant);
}

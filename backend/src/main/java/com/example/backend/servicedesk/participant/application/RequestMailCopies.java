package com.example.backend.servicedesk.participant.application;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.servicedesk.request.domain.RequestId;
import java.util.List;

public interface RequestMailCopies {

    List<EmailAddress> find(RequestId request);

    void add(RequestId request, EmailAddress email);

    boolean remove(RequestId request, EmailAddress email);
}

package com.example.backend.integration.assistant.domain;

import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.servicedesk.request.domain.RequestContent;
import com.example.backend.servicedesk.request.domain.RequestKey;

public sealed interface Proposal {

    int MAX_PER_ANSWER = 3;

    record NewRequest(
            ItServiceKey itService,
            String itServiceName,
            RequestTypeId requestType,
            String requestTypeName,
            RequestContent content)
            implements Proposal {}

    record Reply(RequestKey request, String summary, String body, boolean internal, boolean asStaff)
            implements Proposal {}
}

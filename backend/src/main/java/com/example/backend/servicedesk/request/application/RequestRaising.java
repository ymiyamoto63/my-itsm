package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.application.ItServiceAdministration;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.RequestContent;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.application.StaffOnly;
import java.util.List;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class RequestRaising {

    private final ItServiceAdministration itServices;
    private final RequestOpening opening;

    public RequestRaising(ItServiceAdministration itServices, RequestOpening opening) {
        this.itServices = itServices;
        this.opening = opening;
    }

    @StaffOnly
    @Transactional
    public ServiceRequest raise(
            User actor,
            ItServiceKey itService,
            RequestTypeId typeId,
            String summary,
            String details,
            Priority priority) {
        return opening.open(
                actor,
                itServices.getItService(itService),
                itServices.getRequestType(itService, typeId),
                new RequestContent(summary, details, List.of()),
                priority);
    }
}

package com.example.backend.request.application;

import com.example.backend.identity.domain.UserId;
import com.example.backend.project.domain.RequestType;
import com.example.backend.project.domain.ServiceProject;
import com.example.backend.request.domain.RequestContent;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.request.domain.ServiceRequest;
import java.util.List;
import java.util.Optional;

public interface ServiceRequests {

    ServiceRequest open(ServiceProject project, RequestType type, RequestContent content, UserId reporter);

    Optional<ServiceRequest> findByKey(RequestKey key);

    List<ServiceRequest> findByReporter(UserId reporter);
}

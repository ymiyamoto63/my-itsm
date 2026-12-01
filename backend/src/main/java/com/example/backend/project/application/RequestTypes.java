package com.example.backend.project.application;

import com.example.backend.project.domain.ProjectId;
import com.example.backend.project.domain.RequestType;
import com.example.backend.project.domain.RequestTypeDraft;
import com.example.backend.project.domain.RequestTypeId;
import java.util.List;
import java.util.Optional;

public interface RequestTypes {

    List<RequestType> findByProject(ProjectId project);

    Optional<RequestType> find(ProjectId project, RequestTypeId id);

    boolean isStandardChange(RequestTypeId id);

    RequestTypeId insert(ProjectId project, RequestTypeDraft draft);

    void update(RequestTypeId id, RequestTypeDraft draft);

    void delete(RequestTypeId id);
}

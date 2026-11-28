package com.example.backend.project.application;

import com.example.backend.project.domain.FieldDraft;
import com.example.backend.project.domain.FieldId;
import com.example.backend.project.domain.FormField;
import com.example.backend.project.domain.ProjectDetails;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.project.domain.RequestType;
import com.example.backend.project.domain.RequestTypeDraft;
import com.example.backend.project.domain.RequestTypeId;
import com.example.backend.project.domain.ServiceProject;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import java.util.List;
import java.util.Objects;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class ProjectAdministration {

    private final ServiceProjects projects;
    private final RequestTypes requestTypes;

    public ProjectAdministration(ServiceProjects projects, RequestTypes requestTypes) {
        this.projects = projects;
        this.requestTypes = requestTypes;
    }

    @Transactional(readOnly = true)
    public List<ServiceProject> listProjects() {
        return projects.findAll();
    }

    @Transactional(readOnly = true)
    public ServiceProject getProject(ProjectKey key) {
        return projects.findByKey(key).orElseThrow(() -> new NotFoundException("no project " + key.value()));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ServiceProject createProject(ProjectKey key, ProjectDetails details) {
        return projects.insert(key, details);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public ServiceProject updateProject(ProjectKey key, ProjectDetails details) {
        ServiceProject updated = new ServiceProject(getProject(key).id(), key, details);
        projects.update(updated);
        return updated;
    }

    @Transactional(readOnly = true)
    public List<RequestType> listRequestTypes(ProjectKey key) {
        return requestTypes.findByProject(getProject(key).id());
    }

    @Transactional(readOnly = true)
    public RequestType getRequestType(ProjectKey key, RequestTypeId id) {
        return requestTypes
                .find(getProject(key).id(), id)
                .orElseThrow(() -> new NotFoundException("no request type " + id.value()));
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public RequestType createRequestType(ProjectKey key, RequestTypeDraft draft) {
        if (draft.fields().stream().anyMatch(field -> field.id() != null)) {
            throw new InvalidInputException("a new request type cannot reuse existing fields");
        }
        RequestTypeId id = requestTypes.insert(getProject(key).id(), draft);
        return getRequestType(key, id);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public RequestType updateRequestType(ProjectKey key, RequestTypeId id, RequestTypeDraft draft) {
        Set<FieldId> current =
                getRequestType(key, id).fields().stream().map(FormField::id).collect(Collectors.toSet());
        boolean refersToForeignField = draft.fields().stream()
                .map(FieldDraft::id)
                .filter(Objects::nonNull)
                .anyMatch(fieldId -> !current.contains(fieldId));
        if (refersToForeignField) {
            throw new InvalidInputException("a field does not belong to this request type");
        }
        requestTypes.update(id, draft);
        return getRequestType(key, id);
    }

    @PreAuthorize("hasRole('ADMIN')")
    @Transactional
    public void deleteRequestType(ProjectKey key, RequestTypeId id) {
        requestTypes.delete(getRequestType(key, id).id());
    }
}

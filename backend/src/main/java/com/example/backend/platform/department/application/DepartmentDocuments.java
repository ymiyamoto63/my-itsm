package com.example.backend.platform.department.application;

import com.example.backend.platform.department.domain.Department;
import com.example.backend.platform.department.domain.DepartmentChanged;
import com.example.backend.platform.department.domain.DepartmentDocument;
import com.example.backend.platform.department.domain.DepartmentDocumentFile;
import com.example.backend.platform.department.domain.DepartmentDocumentId;
import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.department.domain.DocumentUpload;
import com.example.backend.platform.department.domain.FoundDocument;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.ForbiddenException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SearchTerms;
import com.example.backend.shared.domain.SettingChange;
import java.util.List;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class DepartmentDocuments {

    public static final int MAX_PER_DEPARTMENT = 200;

    private final Departments departments;
    private final DepartmentDocumentStore documents;
    private final DocumentReader reader;
    private final ApplicationEventPublisher events;

    DepartmentDocuments(
            Departments departments,
            DepartmentDocumentStore documents,
            DocumentReader reader,
            ApplicationEventPublisher events) {
        this.departments = departments;
        this.documents = documents;
        this.reader = reader;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<DepartmentDocument> list(User viewer, DepartmentId id) {
        return documents.findByDepartment(readable(viewer, id).id());
    }

    @Transactional(readOnly = true)
    public DepartmentDocumentFile download(User viewer, DepartmentId id, DepartmentDocumentId document) {
        return documents
                .find(readable(viewer, id).id(), document)
                .orElseThrow(() -> new NotFoundException("no document " + document.value()));
    }

    @Transactional
    public DepartmentDocument add(User actor, DepartmentId id, DocumentUpload upload) {
        Department department = sharable(actor, id);
        if (documents.count(id) >= MAX_PER_DEPARTMENT) {
            throw new ConflictException("a department keeps at most " + MAX_PER_DEPARTMENT + " documents");
        }
        DepartmentDocument added = documents.insert(id, upload, reader.textOf(upload), actor.id());
        publish(
                actor,
                department,
                DepartmentChanged.Kind.DOCUMENT_ADDED,
                new SettingChange("document", "", added.title()));
        return added;
    }

    @Transactional
    public void delete(User actor, DepartmentId id, DepartmentDocumentId document) {
        Department department = sharable(actor, id);
        DepartmentDocument deleted = documents
                .find(id, document)
                .orElseThrow(() -> new NotFoundException("no document " + document.value()))
                .document();
        documents.delete(document);
        publish(
                actor,
                department,
                DepartmentChanged.Kind.DOCUMENT_DELETED,
                new SettingChange("document", deleted.title(), ""));
    }

    @Transactional(readOnly = true)
    public List<FoundDocument> search(User viewer, SearchTerms terms) {
        List<DepartmentId> readable = departments.findAll().stream()
                .filter(department -> mayRead(viewer, department))
                .map(Department::id)
                .toList();
        return documents.withTexts(readable).stream()
                .filter(found ->
                        terms.matches(found.document().title(), found.document().fileName(), found.text()))
                .toList();
    }

    private Department readable(User viewer, DepartmentId id) {
        return departments
                .findById(id)
                .filter(department -> mayRead(viewer, department))
                .orElseThrow(() -> new NotFoundException("no department " + id.value()));
    }

    private Department sharable(User actor, DepartmentId id) {
        Department department = readable(actor, id);
        if (actor.role() != Role.ADMIN && !department.letsShareDocuments(actor.id())) {
            throw new ForbiddenException("contract members of " + department.name() + " only read its documents");
        }
        return department;
    }

    private static boolean mayRead(User viewer, Department department) {
        return viewer.role() == Role.ADMIN || department.hasMember(viewer.id());
    }

    private void publish(User actor, Department department, DepartmentChanged.Kind kind, SettingChange change) {
        events.publishEvent(new DepartmentChanged(actor, department.name(), kind, List.of(change)));
    }
}

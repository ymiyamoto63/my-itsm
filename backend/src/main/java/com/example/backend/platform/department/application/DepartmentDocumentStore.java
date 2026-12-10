package com.example.backend.platform.department.application;

import com.example.backend.platform.department.domain.DepartmentDocument;
import com.example.backend.platform.department.domain.DepartmentDocumentFile;
import com.example.backend.platform.department.domain.DepartmentDocumentId;
import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.department.domain.DocumentUpload;
import com.example.backend.platform.department.domain.FoundDocument;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.shared.domain.SearchTerms;
import java.util.List;
import java.util.Optional;

public interface DepartmentDocumentStore {

    List<DepartmentDocument> findByDepartment(DepartmentId department);

    Optional<DepartmentDocumentFile> find(DepartmentId department, DepartmentDocumentId id);

    List<FoundDocument> search(List<DepartmentId> departments, SearchTerms terms, int limit);

    int count(DepartmentId department);

    DepartmentDocument insert(DepartmentId department, DocumentUpload upload, String text, UserId uploader);

    void delete(DepartmentDocumentId id);
}

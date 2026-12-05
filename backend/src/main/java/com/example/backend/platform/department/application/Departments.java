package com.example.backend.platform.department.application;

import com.example.backend.platform.department.domain.Department;
import com.example.backend.platform.department.domain.DepartmentDraft;
import com.example.backend.platform.department.domain.DepartmentId;
import java.util.List;
import java.util.Optional;

public interface Departments {

    List<Department> findAll();

    Optional<Department> findById(DepartmentId id);

    Department insert(DepartmentDraft draft);

    Department update(DepartmentId id, DepartmentDraft draft);

    void delete(DepartmentId id);
}

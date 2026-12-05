package com.example.backend.platform.department.application;

import com.example.backend.platform.department.domain.DepartmentId;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.domain.ForbiddenException;
import com.example.backend.shared.domain.NotFoundException;
import org.springframework.stereotype.Component;

@Component
public class DepartmentLeads {

    private final Departments departments;

    DepartmentLeads(Departments departments) {
        this.departments = departments;
    }

    public void check(User actor, DepartmentId id) {
        if (actor.role() == Role.ADMIN) {
            return;
        }
        boolean leads = departments
                .findById(id)
                .orElseThrow(() -> new NotFoundException("no department " + id.value()))
                .isLedBy(actor.id());
        if (!leads) {
            throw new ForbiddenException("only admins and leads of the department change its settings");
        }
    }
}

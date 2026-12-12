package com.example.backend.platform.team.application;

import com.example.backend.platform.department.domain.DepartmentChanged;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class DepartmentMembership {

    private final Teams teams;

    DepartmentMembership(Teams teams) {
        this.teams = teams;
    }

    @EventListener
    void departmentChanged(DepartmentChanged change) {
        teams.removeMembersOutsideDepartments();
    }
}

package com.example.backend.platform.team.application;

import com.example.backend.platform.department.domain.DepartmentChanged;
import com.example.backend.platform.itservice.domain.ItServiceSetting;
import com.example.backend.platform.itservice.domain.ItServiceSettingChanged;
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

    @EventListener
    void itServiceChanged(ItServiceSettingChanged change) {
        if (change.setting() == ItServiceSetting.DETAILS) {
            teams.removeMembersOutsideDepartments();
            teams.releaseRequestTypesOfOtherDepartments();
        }
    }
}

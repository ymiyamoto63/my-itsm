package com.example.backend.platform.team.application;

import com.example.backend.platform.department.domain.DepartmentChanged;
import com.example.backend.platform.supportdesk.domain.SupportDeskSetting;
import com.example.backend.platform.supportdesk.domain.SupportDeskSettingChanged;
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
    void supportDeskChanged(SupportDeskSettingChanged change) {
        if (change.setting() == SupportDeskSetting.DETAILS) {
            teams.removeMembersOutsideDepartments();
        }
    }
}

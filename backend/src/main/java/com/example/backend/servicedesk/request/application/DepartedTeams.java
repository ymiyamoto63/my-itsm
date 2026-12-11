package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.itservice.domain.ItServiceSetting;
import com.example.backend.platform.itservice.domain.ItServiceSettingChanged;
import com.example.backend.servicedesk.request.domain.Actor;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class DepartedTeams {

    private final ServiceRequests requests;
    private final RequestChanges changes;

    DepartedTeams(ServiceRequests requests, RequestChanges changes) {
        this.requests = requests;
        this.changes = changes;
    }

    @EventListener
    void itServiceChanged(ItServiceSettingChanged change) {
        if (change.setting() == ItServiceSetting.DETAILS) {
            requests.findOpenWithTeamOfAnotherDepartment(change.itService())
                    .forEach(key -> changes.assignTeam(key, Actor.of(change.actor()), null));
        }
    }
}

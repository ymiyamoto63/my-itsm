package com.example.backend.servicedesk.routing.application;

import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.team.application.TeamDirectory;
import com.example.backend.servicedesk.request.application.RequestChanges;
import com.example.backend.servicedesk.request.domain.Actor;
import com.example.backend.servicedesk.request.domain.RequestSubmitted;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import org.springframework.context.event.EventListener;
import org.springframework.stereotype.Component;

@Component
class TeamRouting {

    static final Actor ROUTER = new Actor.Rule("リクエストタイプの担当チーム");

    private final TeamDirectory teams;
    private final RequestChanges changes;

    TeamRouting(TeamDirectory teams, RequestChanges changes) {
        this.teams = teams;
        this.changes = changes;
    }

    @EventListener
    void route(RequestSubmitted event) {
        ServiceRequest request = event.request();
        RequestTypeId type = request.requestTypeId();
        if (type != null) {
            teams.handling(type).ifPresent(team -> changes.handOver(request.key(), ROUTER, team));
        }
    }
}

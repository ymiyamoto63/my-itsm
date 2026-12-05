package com.example.backend.platform.supportdesk.application;

import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.domain.SupportDesk;
import com.example.backend.platform.supportdesk.domain.SupportDeskAgentMembers;
import com.example.backend.platform.supportdesk.domain.SupportDeskAgents;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.platform.supportdesk.domain.SupportDeskSetting;
import com.example.backend.platform.supportdesk.domain.SupportDeskSettingChanged;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.SettingChange;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class SupportDeskAgentAdministration {

    private final SupportDeskAdministration supportDesks;
    private final SupportDeskAgentLists lists;
    private final Users users;
    private final ApplicationEventPublisher events;

    public SupportDeskAgentAdministration(
            SupportDeskAdministration supportDesks,
            SupportDeskAgentLists lists,
            Users users,
            ApplicationEventPublisher events) {
        this.supportDesks = supportDesks;
        this.lists = lists;
        this.users = users;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public SupportDeskAgentMembers get(SupportDeskKey key) {
        return members(lists.find(supportDesks.getSupportDesk(key).id()));
    }

    @Transactional
    public SupportDeskAgentMembers update(SupportDeskKey key, SupportDeskAgents agents, User actor) {
        SupportDesk supportDesk = supportDesks.getSupportDesk(key);
        SupportDeskAgentMembers before = members(lists.find(supportDesk.id()));
        SupportDeskAgentMembers after = members(agents);
        lists.save(supportDesk.id(), agents);
        List<SettingChange> changes = SettingChange.differences(
                new SettingChange(
                        "agentAccess", before.access().name(), after.access().name()),
                new SettingChange("supportDeskAgents", names(before), names(after)));
        if (!changes.isEmpty()) {
            events.publishEvent(new SupportDeskSettingChanged(actor, key, SupportDeskSetting.AGENTS, null, changes));
        }
        return after;
    }

    private SupportDeskAgentMembers members(SupportDeskAgents agents) {
        return new SupportDeskAgentMembers(
                agents.access(),
                agents.agents().stream()
                        .map(this::agent)
                        .sorted(Comparator.comparing(User::displayName))
                        .toList());
    }

    private User agent(UserId id) {
        return users.findById(id)
                .filter(user -> user.role() == Role.AGENT)
                .orElseThrow(() -> new InvalidInputException(id.value() + " must be an agent"));
    }

    private static String names(SupportDeskAgentMembers members) {
        return members.agents().stream().map(User::displayName).collect(Collectors.joining("、"));
    }
}

package com.example.backend.platform.supportdesk.application;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.domain.SupportDeskAgents;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import java.util.Set;

public interface SupportDeskAgentLists {

    SupportDeskAgents find(SupportDeskId supportDesk);

    void save(SupportDeskId supportDesk, SupportDeskAgents agents);

    Set<SupportDeskKey> closedTo(UserId agent);
}

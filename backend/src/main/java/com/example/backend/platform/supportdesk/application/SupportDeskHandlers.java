package com.example.backend.platform.supportdesk.application;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import java.util.Set;

public interface SupportDeskHandlers {

    Set<SupportDeskKey> closedTo(UserId agent);

    Set<SupportDeskId> handledBy(UserId agent);

    boolean belongsToDepartmentOf(UserId staff, SupportDeskKey supportDesk);

    boolean leadsDepartmentOf(UserId staff, SupportDeskKey supportDesk);

    boolean approvesFor(UserId staff, SupportDeskKey supportDesk);
}

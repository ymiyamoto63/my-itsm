package com.example.backend.platform.itservice.application;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import java.util.List;
import java.util.Set;

public interface ItServiceHandlers {

    Set<ItServiceKey> closedTo(UserId agent);

    Set<ItServiceId> handledBy(UserId agent);

    boolean leadsDepartmentOf(UserId staff, ItServiceKey itService);

    boolean approvesFor(UserId staff, ItServiceKey itService);

    List<UserId> approversOf(ItServiceKey itService);

    Set<ItServiceKey> approvedBy(UserId staff);

    boolean repliesNeedApproval(ItServiceKey itService);
}

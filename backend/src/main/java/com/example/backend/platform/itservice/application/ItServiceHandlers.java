package com.example.backend.platform.itservice.application;

import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import java.util.Set;

public interface ItServiceHandlers {

    Set<ItServiceKey> closedTo(UserId agent);

    Set<ItServiceId> handledBy(UserId agent);

    boolean belongsToDepartmentOf(UserId staff, ItServiceKey itService);

    boolean leadsDepartmentOf(UserId staff, ItServiceKey itService);

    boolean approvesFor(UserId staff, ItServiceKey itService);
}

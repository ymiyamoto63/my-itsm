package com.example.backend.servicedesk.recurringwork.application;

import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.servicedesk.recurringwork.domain.RecurringWork;
import com.example.backend.servicedesk.recurringwork.domain.RecurringWorkId;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public interface RecurringWorks {

    record Scheduled(
            RecurringWork work,
            String reporterName,
            @Nullable Instant nextRunAt) {}

    record Due(RecurringWork work, ItServiceId itServiceId, ItServiceKey itService, Instant nextRunAt) {}

    List<Scheduled> list(ItServiceId itService);

    Optional<RecurringWork> find(ItServiceId itService, RecurringWorkId id);

    int count(ItServiceId itService);

    void save(ItServiceId itService, RecurringWork work, @Nullable Instant nextRunAt);

    void remove(RecurringWorkId id);

    List<Due> due(Instant now);

    boolean advance(RecurringWorkId id, Instant from, @Nullable Instant to);
}

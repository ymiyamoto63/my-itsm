package com.example.backend.selfservice.announcement.application;

import com.example.backend.platform.itservice.domain.ItServiceId;
import com.example.backend.selfservice.announcement.domain.Announcement;
import com.example.backend.selfservice.announcement.domain.AnnouncementDraft;
import com.example.backend.selfservice.announcement.domain.AnnouncementId;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public interface Announcements {

    List<Announcement> findAll();

    List<Announcement> findFor(Collection<ItServiceId> itServices);

    List<Announcement> findOutages(ItServiceId itService, Instant from, Instant to);

    Optional<Announcement> find(AnnouncementId id);

    List<Announcement> findByIds(Collection<AnnouncementId> ids);

    int count();

    Announcement insert(@Nullable ItServiceId itService, AnnouncementDraft draft);

    Announcement update(AnnouncementId id, @Nullable ItServiceId itService, AnnouncementDraft draft);

    void markNotified(AnnouncementId id, Instant at);

    void delete(AnnouncementId id);
}

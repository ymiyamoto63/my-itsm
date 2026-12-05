package com.example.backend.selfservice.announcement.application;

import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.selfservice.announcement.domain.Announcement;
import com.example.backend.selfservice.announcement.domain.AnnouncementDraft;
import com.example.backend.selfservice.announcement.domain.AnnouncementId;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public interface Announcements {

    List<Announcement> findAll();

    List<Announcement> findFor(@Nullable SupportDeskId supportDesk);

    Optional<Announcement> find(AnnouncementId id);

    int count();

    Announcement insert(@Nullable SupportDeskId supportDesk, AnnouncementDraft draft);

    Announcement update(AnnouncementId id, @Nullable SupportDeskId supportDesk, AnnouncementDraft draft);

    void delete(AnnouncementId id);
}

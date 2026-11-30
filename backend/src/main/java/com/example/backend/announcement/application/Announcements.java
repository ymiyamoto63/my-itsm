package com.example.backend.announcement.application;

import com.example.backend.announcement.domain.Announcement;
import com.example.backend.announcement.domain.AnnouncementDraft;
import com.example.backend.announcement.domain.AnnouncementId;
import com.example.backend.project.domain.ProjectId;
import java.util.List;
import java.util.Optional;
import org.jspecify.annotations.Nullable;

public interface Announcements {

    List<Announcement> findAll();

    List<Announcement> findFor(@Nullable ProjectId project);

    Optional<Announcement> find(AnnouncementId id);

    int count();

    Announcement insert(@Nullable ProjectId project, AnnouncementDraft draft);

    Announcement update(AnnouncementId id, @Nullable ProjectId project, AnnouncementDraft draft);

    void delete(AnnouncementId id);
}

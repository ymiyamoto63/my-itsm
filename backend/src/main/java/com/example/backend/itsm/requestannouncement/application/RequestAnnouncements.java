package com.example.backend.itsm.requestannouncement.application;

import com.example.backend.selfservice.announcement.domain.AnnouncementId;
import com.example.backend.servicedesk.request.domain.RequestId;
import java.util.List;

public interface RequestAnnouncements {

    List<AnnouncementId> announcementsOf(RequestId request);

    void link(RequestId request, AnnouncementId announcement);
}

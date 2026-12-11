package com.example.backend.itsm.requestannouncement.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.itservice.domain.WorkCategory;
import com.example.backend.selfservice.announcement.application.AnnouncementBoard;
import com.example.backend.selfservice.announcement.domain.Announcement;
import com.example.backend.selfservice.announcement.domain.AnnouncementDraft;
import com.example.backend.servicedesk.request.application.RequestChanges;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.List;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class RequestAnnouncementDesk {

    private static final Set<WorkCategory> ANNOUNCED = Set.of(WorkCategory.INCIDENT, WorkCategory.CHANGE);

    private final RequestChanges changes;
    private final RequestAnnouncements links;
    private final AnnouncementBoard board;

    public RequestAnnouncementDesk(RequestChanges changes, RequestAnnouncements links, AnnouncementBoard board) {
        this.changes = changes;
        this.links = links;
        this.board = board;
    }

    @Transactional(readOnly = true)
    public List<Announcement> of(RequestKey key) {
        return board.listed(links.announcementsOf(changes.get(key).id()));
    }

    @AdminOnly
    @Transactional
    public Announcement announce(RequestKey key, AnnouncementDraft draft, User actor) {
        ServiceRequest request = changes.editable(key);
        if (!ANNOUNCED.contains(request.workCategory())) {
            throw new InvalidInputException("only an incident or a change announces its work");
        }
        Announcement created = board.create(draft, actor);
        links.link(request.id(), created.id());
        return created;
    }
}

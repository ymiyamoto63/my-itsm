package com.example.backend.selfservice.announcement.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.supportdesk.application.SupportDesks;
import com.example.backend.platform.supportdesk.domain.SupportDeskId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.selfservice.announcement.domain.Announcement;
import com.example.backend.selfservice.announcement.domain.AnnouncementChanged;
import com.example.backend.selfservice.announcement.domain.AnnouncementDraft;
import com.example.backend.selfservice.announcement.domain.AnnouncementId;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.NotFoundException;
import com.example.backend.shared.domain.SettingChange;
import java.time.Instant;
import java.util.List;
import java.util.Objects;
import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class AnnouncementBoard {

    public static final int MAX_ANNOUNCEMENTS = 200;

    private final SupportDesks supportDesks;
    private final Announcements announcements;
    private final ApplicationEventPublisher events;

    public AnnouncementBoard(SupportDesks supportDesks, Announcements announcements, ApplicationEventPublisher events) {
        this.supportDesks = supportDesks;
        this.announcements = announcements;
        this.events = events;
    }

    @Transactional(readOnly = true)
    public List<Announcement> list() {
        return announcements.findAll();
    }

    @SignedIn
    @Transactional(readOnly = true)
    public List<Announcement> shownNow(@Nullable SupportDeskKey supportDesk) {
        Instant now = Instant.now();
        return announcements.findFor(supportDesk == null ? null : supportDeskId(supportDesk)).stream()
                .filter(announcement -> announcement.isShownAt(now))
                .toList();
    }

    @Transactional
    public Announcement create(AnnouncementDraft draft, User actor) {
        if (announcements.count() >= MAX_ANNOUNCEMENTS) {
            throw new InvalidInputException("there are at most " + MAX_ANNOUNCEMENTS + " announcements");
        }
        Announcement created = announcements.insert(scope(draft), draft);
        publish(actor, created, AnnouncementChanged.Kind.CREATED, changes(null, draft));
        return created;
    }

    @Transactional
    public Announcement change(AnnouncementId id, AnnouncementDraft draft, User actor) {
        Announcement before = existing(id);
        Announcement after = announcements.update(id, scope(draft), draft);
        List<SettingChange> changes = changes(before.draft(), draft);
        if (!changes.isEmpty()) {
            publish(actor, after, AnnouncementChanged.Kind.CHANGED, changes);
        }
        return after;
    }

    @Transactional
    public void delete(AnnouncementId id, User actor) {
        Announcement announcement = existing(id);
        announcements.delete(id);
        publish(
                actor,
                announcement,
                AnnouncementChanged.Kind.DELETED,
                List.of(new SettingChange("title", announcement.draft().title(), "")));
    }

    private static List<SettingChange> changes(@Nullable AnnouncementDraft before, AnnouncementDraft after) {
        return SettingChange.differences(
                new SettingChange("title", before == null ? "" : before.title(), after.title()),
                new SettingChange("body", before == null ? "" : before.body(), after.body()),
                new SettingChange(
                        "tone",
                        before == null ? "" : before.tone().name(),
                        after.tone().name()),
                new SettingChange("scope", before == null ? "" : scopeName(before), scopeName(after)),
                new SettingChange("period", before == null ? "" : period(before), period(after)));
    }

    private static String scopeName(AnnouncementDraft draft) {
        SupportDeskKey supportDesk = draft.supportDesk();
        return supportDesk == null ? "ヘルプセンター全体" : supportDesk.value();
    }

    private static String period(AnnouncementDraft draft) {
        return draft.startsAt() + " 〜 " + Objects.toString(draft.endsAt(), "");
    }

    private void publish(
            User actor, Announcement announcement, AnnouncementChanged.Kind kind, List<SettingChange> changes) {
        events.publishEvent(new AnnouncementChanged(actor, announcement.draft().title(), kind, changes));
    }

    private @Nullable SupportDeskId scope(AnnouncementDraft draft) {
        SupportDeskKey supportDesk = draft.supportDesk();
        return supportDesk == null ? null : supportDeskId(supportDesk);
    }

    private SupportDeskId supportDeskId(SupportDeskKey key) {
        return supportDesks
                .findByKey(key)
                .orElseThrow(() -> new NotFoundException("no supportDesk " + key.value()))
                .id();
    }

    private Announcement existing(AnnouncementId id) {
        return announcements.find(id).orElseThrow(() -> new NotFoundException("no announcement " + id.value()));
    }
}

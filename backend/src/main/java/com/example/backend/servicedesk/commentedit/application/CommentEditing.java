package com.example.backend.servicedesk.commentedit.application;

import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.servicedesk.request.application.RequestActivities;
import com.example.backend.servicedesk.request.application.RequestChanges;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.ActivityId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.ForbiddenException;
import com.example.backend.shared.domain.NotFoundException;
import java.time.Clock;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class CommentEditing {

    private final RequestChanges changes;
    private final RequestActivities activities;
    private final Clock clock;

    public CommentEditing(RequestChanges changes, RequestActivities activities, Clock clock) {
        this.clock = clock;
        this.changes = changes;
        this.activities = activities;
    }

    @Transactional
    public void edit(User editor, RequestKey key, ActivityId id, String body) {
        Activity activity = find(key, id);
        if (!isAuthor(editor, activity)) {
            throw new ForbiddenException("only the author can edit a comment");
        }
        replace(id, comment(activity), comment(activity).edited(body, clock.instant()));
    }

    @Transactional
    public void delete(User user, RequestKey key, ActivityId id) {
        Activity activity = find(key, id);
        if (!isAuthor(user, activity) && user.role() != Role.ADMIN) {
            throw new ForbiddenException("only the author or an admin can delete a comment");
        }
        replace(id, comment(activity), comment(activity).removed());
    }

    private void replace(ActivityId id, ActivityChange.Commented before, ActivityChange.Commented after) {
        if (!activities.replaceComment(id, before, after)) {
            throw new ConflictException("the comment changed since it was read");
        }
    }

    private Activity find(RequestKey key, ActivityId id) {
        return activities
                .find(changes.get(key).id(), id)
                .filter(activity -> activity.change() instanceof ActivityChange.Commented comment && !comment.deleted())
                .orElseThrow(() -> new NotFoundException("no comment " + id.value()));
    }

    private static ActivityChange.Commented comment(Activity activity) {
        return (ActivityChange.Commented) activity.change();
    }

    private static boolean isAuthor(User user, Activity activity) {
        return activity.actor()
                .person()
                .filter(person -> person.id().equals(user.id()))
                .isPresent();
    }
}

package com.example.backend.commentedit.application;

import com.example.backend.identity.domain.Role;
import com.example.backend.identity.domain.User;
import com.example.backend.request.application.RequestActivities;
import com.example.backend.request.application.RequestChanges;
import com.example.backend.request.domain.Activity;
import com.example.backend.request.domain.ActivityChange;
import com.example.backend.request.domain.ActivityId;
import com.example.backend.request.domain.Actor;
import com.example.backend.request.domain.RequestKey;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.ForbiddenException;
import com.example.backend.shared.domain.NotFoundException;
import java.time.Instant;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class CommentEditing {

    private final RequestChanges changes;
    private final RequestActivities activities;

    public CommentEditing(RequestChanges changes, RequestActivities activities) {
        this.changes = changes;
        this.activities = activities;
    }

    @Transactional
    public void edit(User editor, RequestKey key, ActivityId id, String body) {
        Activity activity = find(key, id);
        if (!isAuthor(editor, activity)) {
            throw new ForbiddenException("only the author can edit a comment");
        }
        activities.replaceComment(id, comment(activity).edited(body, Instant.now()));
    }

    @Transactional
    public void delete(User user, RequestKey key, ActivityId id) {
        Activity activity = find(key, id);
        if (!isAuthor(user, activity) && user.role() != Role.ADMIN) {
            throw new ForbiddenException("only the author or an admin can delete a comment");
        }
        activities.replaceComment(id, comment(activity).removed());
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
        return activity.actor() instanceof Actor.Person(var person)
                && person.id().equals(user.id());
    }
}

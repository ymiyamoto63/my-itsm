package com.example.backend.servicedesk.request.infrastructure;

import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.platform.workflow.domain.StatusLabel;
import com.example.backend.servicedesk.request.application.RequestActivities;
import com.example.backend.servicedesk.request.domain.Activity;
import com.example.backend.servicedesk.request.domain.ActivityChange;
import com.example.backend.servicedesk.request.domain.ActivityId;
import com.example.backend.servicedesk.request.domain.Actor;
import com.example.backend.servicedesk.request.domain.ApprovalDecision;
import com.example.backend.servicedesk.request.domain.Attachment;
import com.example.backend.servicedesk.request.domain.ChangeRisk;
import com.example.backend.servicedesk.request.domain.Labels;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.ReplyReview;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.RequestKey;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.Instant;
import java.time.OffsetDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.UUID;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcRequestActivities implements RequestActivities {

    private enum Kind {
        STATUS_CHANGED,
        ASSIGNEE_CHANGED,
        PRIORITY_CHANGED,
        COMMENTED,
        APPROVAL_DECIDED,
        CHANGE_PLANNED,
        LABELS_CHANGED,
        TEAM_CHANGED,
        MOVED
    }

    private record Row(
            Kind kind,
            @Nullable String from,
            @Nullable String to,
            @Nullable String fromName,
            @Nullable String toName,
            @Nullable UUID fromUser,
            @Nullable UUID toUser,
            @Nullable String body,
            boolean internal,
            @Nullable ReplyReview review) {}

    private final JdbcClient jdbc;

    JdbcRequestActivities(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Activity record(RequestId request, Actor actor, ActivityChange change) {
        Row row = toRow(change);
        Map.Entry<UUID, OffsetDateTime> recorded = jdbc.sql("""
                        WITH activity AS (
                            INSERT INTO request_activity
                                (request_id, actor_id, rule_name, mail_copy, kind, from_value, to_value, from_name, to_name,
                                 from_user_id, to_user_id)
                            VALUES (:request, :actor, :rule, :mailCopy, :kind, :from, :to, :fromName, :toName,
                                    :fromUser, :toUser)
                            RETURNING id, kind, created_at),
                        comment AS (
                            INSERT INTO request_comments
                                (activity_id, kind, body, internal, reply_review, reviewer_id, decline_reason)
                            SELECT id, kind, :body, :internal, :review, :reviewer, :declineReason
                            FROM activity
                            WHERE kind = 'COMMENTED')
                        SELECT id, created_at FROM activity
                        """)
                .param("request", request.value())
                .param(
                        "actor",
                        actor.person().map(person -> person.id().value()).orElse(null),
                        Types.OTHER)
                .param("rule", actor instanceof Actor.Rule(String name) ? name : null, Types.VARCHAR)
                .param(
                        "mailCopy",
                        actor instanceof Actor.MailCopy(EmailAddress address) ? address.value() : null,
                        Types.VARCHAR)
                .param("kind", row.kind().name())
                .param("from", row.from())
                .param("to", row.to())
                .param("fromName", row.fromName())
                .param("toName", row.toName())
                .param("fromUser", row.fromUser(), Types.OTHER)
                .param("toUser", row.toUser(), Types.OTHER)
                .param("body", row.body(), Types.VARCHAR)
                .param("internal", row.internal())
                .param("review", stateOf(row.review()), Types.VARCHAR)
                .param("reviewer", reviewerOf(row.review()), Types.OTHER)
                .param("declineReason", reasonOf(row.review()), Types.VARCHAR)
                .query((rs, rowNum) ->
                        Map.entry(rs.getObject("id", UUID.class), rs.getObject("created_at", OffsetDateTime.class)))
                .single();
        if (change instanceof ActivityChange.Commented comment
                && !comment.attachments().isEmpty()) {
            jdbc.sql(
                            "UPDATE attachments SET activity_id = :activity WHERE id = ANY(:ids) AND activity_id IS NULL AND request_id IS NULL")
                    .param("activity", recorded.getKey())
                    .param(
                            "ids",
                            comment.attachments().stream()
                                    .map(attachment -> attachment.id().value())
                                    .toArray(UUID[]::new))
                    .update();
        }
        if (change instanceof ActivityChange.Commented comment
                && !comment.mentioned().isEmpty()) {
            jdbc.sql("INSERT INTO activity_mentions (activity_id, user_id) SELECT :activity, unnest(:users)")
                    .param("activity", recorded.getKey())
                    .param(
                            "users",
                            comment.mentioned().stream()
                                    .map(person -> person.id().value())
                                    .toArray(UUID[]::new))
                    .update();
        }
        return new Activity(
                new ActivityId(recorded.getKey()),
                actor,
                change,
                recorded.getValue().toInstant());
    }

    @Override
    public List<Activity> findByRequest(RequestId request) {
        return findByRequests(List.of(request)).getOrDefault(request, List.of());
    }

    @Override
    public Map<RequestId, List<Activity>> findByRequests(List<RequestId> requests) {
        UUID[] ids = requests.stream().map(RequestId::value).toArray(UUID[]::new);
        Map<UUID, List<Attachment>> attachments = jdbc
                .sql("""
                        SELECT t.id, t.activity_id, t.file_name, t.content_type, t.size_bytes
                        FROM attachments t
                        JOIN request_activity a ON a.id = t.activity_id
                        WHERE a.request_id = ANY(:requests)
                        ORDER BY t.uploaded_at, t.id
                        """)
                .param("requests", ids)
                .query((rs, rowNum) -> Map.entry(rs.getObject("activity_id", UUID.class), JdbcAttachments.map(rs)))
                .list()
                .stream()
                .collect(Collectors.groupingBy(
                        Map.Entry::getKey, Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
        Map<UUID, List<Participant>> mentions = jdbc
                .sql("""
                        SELECT m.activity_id, u.id, u.display_name
                        FROM activity_mentions m
                        JOIN request_activity a ON a.id = m.activity_id
                        JOIN users u ON u.id = m.user_id
                        WHERE a.request_id = ANY(:requests)
                        """)
                .param("requests", ids)
                .query((rs, rowNum) -> Map.entry(
                        rs.getObject("activity_id", UUID.class),
                        new Participant(new UserId(rs.getObject("id", UUID.class)), rs.getString("display_name"))))
                .list()
                .stream()
                .collect(Collectors.groupingBy(
                        Map.Entry::getKey, Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
        return jdbc
                .sql("""
                        SELECT a.id, a.request_id, a.kind, a.from_value, a.to_value, a.from_name AS from_status, a.to_name AS to_status, c.body, c.internal, c.edited_at, c.deleted, a.created_at,
                               c.reply_review, c.reviewer_id, reviewer.display_name AS reviewer_name, c.decline_reason,
                               a.actor_id, actor.display_name AS actor_name, actor.role AS actor_role, a.rule_name, a.mail_copy,
                               a.from_user_id, from_user.display_name AS from_name,
                               a.to_user_id, to_user.display_name AS to_name
                        FROM request_activity a
                        LEFT JOIN request_comments c ON c.activity_id = a.id
                        LEFT JOIN users actor ON actor.id = a.actor_id
                        LEFT JOIN users from_user ON from_user.id = a.from_user_id
                        LEFT JOIN users to_user ON to_user.id = a.to_user_id
                        LEFT JOIN users reviewer ON reviewer.id = c.reviewer_id
                        WHERE a.request_id = ANY(:requests)
                        ORDER BY a.created_at, a.id
                        """)
                .param("requests", ids)
                .query((rs, rowNum) -> Map.entry(
                        new RequestId(rs.getObject("request_id", UUID.class)), map(rs, attachments, mentions)))
                .list()
                .stream()
                .collect(Collectors.groupingBy(
                        Map.Entry::getKey, Collectors.mapping(Map.Entry::getValue, Collectors.toList())));
    }

    @Override
    public Optional<Activity> find(RequestId request, ActivityId id) {
        return findByRequest(request).stream()
                .filter(activity -> activity.id().equals(id))
                .findFirst();
    }

    @Override
    public boolean decideReply(ActivityId id, @Nullable Instant seenEditedAt, ReplyReview decided, Instant at) {
        return jdbc.sql("""
                        WITH decided AS (
                            UPDATE request_comments
                            SET reply_review = :review, reviewer_id = :reviewer, decline_reason = :declineReason
                            WHERE activity_id = :id AND reply_review = 'PENDING' AND NOT deleted
                              AND edited_at IS NOT DISTINCT FROM :seenEditedAt
                            RETURNING activity_id)
                        UPDATE request_activity
                        SET created_at = CASE WHEN :review = 'APPROVED' THEN :at ELSE created_at END
                        WHERE id IN (SELECT activity_id FROM decided)
                        """)
                        .param("id", id.value())
                        .param("seenEditedAt", timestampOf(seenEditedAt), Types.TIMESTAMP_WITH_TIMEZONE)
                        .param("review", stateOf(decided), Types.VARCHAR)
                        .param("reviewer", reviewerOf(decided), Types.OTHER)
                        .param("declineReason", reasonOf(decided), Types.VARCHAR)
                        .param("at", OffsetDateTime.ofInstant(at, ZoneOffset.UTC))
                        .update()
                == 1;
    }

    @Override
    public boolean replaceComment(ActivityId id, ActivityChange.Commented before, ActivityChange.Commented comment) {
        boolean replaced = jdbc.sql("""
                                UPDATE request_comments
                                SET body = :body, edited_at = :editedAt, deleted = :deleted,
                                    reply_review = :review, reviewer_id = :reviewer, decline_reason = :declineReason
                                WHERE activity_id = :id AND NOT deleted
                                  AND edited_at IS NOT DISTINCT FROM :editedBefore
                                  AND reply_review IS NOT DISTINCT FROM :reviewBefore
                                """)
                        .param("id", id.value())
                        .param("review", stateOf(comment.review()), Types.VARCHAR)
                        .param("reviewer", reviewerOf(comment.review()), Types.OTHER)
                        .param("declineReason", reasonOf(comment.review()), Types.VARCHAR)
                        .param("body", comment.body())
                        .param("editedAt", timestampOf(comment.editedAt()), Types.TIMESTAMP_WITH_TIMEZONE)
                        .param("deleted", comment.deleted())
                        .param("editedBefore", timestampOf(before.editedAt()), Types.TIMESTAMP_WITH_TIMEZONE)
                        .param("reviewBefore", stateOf(before.review()), Types.VARCHAR)
                        .update()
                == 1;
        if (replaced && comment.deleted()) {
            jdbc.sql("DELETE FROM attachments WHERE activity_id = :id")
                    .param("id", id.value())
                    .update();
            jdbc.sql("DELETE FROM activity_mentions WHERE activity_id = :id")
                    .param("id", id.value())
                    .update();
        }
        return replaced;
    }

    private static @Nullable OffsetDateTime timestampOf(@Nullable Instant at) {
        return at == null ? null : OffsetDateTime.ofInstant(at, ZoneOffset.UTC);
    }

    private static @Nullable Instant instantOf(@Nullable OffsetDateTime at) {
        return at == null ? null : at.toInstant();
    }

    private static Row toRow(ActivityChange change) {
        return switch (change) {
            case ActivityChange.StatusChanged(StatusLabel from, StatusLabel to) ->
                new Row(
                        Kind.STATUS_CHANGED,
                        from.category().name(),
                        to.category().name(),
                        from.name(),
                        to.name(),
                        null,
                        null,
                        null,
                        false,
                        null);
            case ActivityChange.AssigneeChanged(Participant from, Participant to) ->
                new Row(Kind.ASSIGNEE_CHANGED, null, null, null, null, idOf(from), idOf(to), null, false, null);
            case ActivityChange.PriorityChanged(Priority from, Priority to) ->
                new Row(Kind.PRIORITY_CHANGED, from.name(), to.name(), null, null, null, null, null, false, null);
            case ActivityChange.LabelsChanged(Labels from, Labels to) ->
                new Row(Kind.LABELS_CHANGED, from.text(), to.text(), null, null, null, null, null, false, null);
            case ActivityChange.Commented comment ->
                new Row(
                        Kind.COMMENTED,
                        null,
                        null,
                        null,
                        null,
                        null,
                        null,
                        comment.body(),
                        comment.internal(),
                        comment.review());
            case ActivityChange.ApprovalDecided(ApprovalDecision decision, Participant onBehalfOf) ->
                new Row(
                        Kind.APPROVAL_DECIDED,
                        null,
                        decision.name(),
                        null,
                        null,
                        null,
                        idOf(onBehalfOf),
                        null,
                        false,
                        null);
            case ActivityChange.ChangePlanned(ChangeRisk risk) ->
                new Row(Kind.CHANGE_PLANNED, null, risk.name(), null, null, null, null, null, false, null);
            case ActivityChange.TeamChanged(String from, String to) ->
                new Row(Kind.TEAM_CHANGED, null, null, from, to, null, null, null, false, null);
            case ActivityChange.Moved(RequestKey from, RequestKey to, String fromItService, String toItService) ->
                new Row(
                        Kind.MOVED,
                        from.value(),
                        to.value(),
                        fromItService,
                        toItService,
                        null,
                        null,
                        null,
                        false,
                        null);
        };
    }

    private static @Nullable String stateOf(@Nullable ReplyReview review) {
        return review == null ? null : review.state().name();
    }

    private static @Nullable UUID reviewerOf(@Nullable ReplyReview review) {
        return review == null ? null : idOf(review.reviewer());
    }

    private static @Nullable String reasonOf(@Nullable ReplyReview review) {
        return review == null ? null : review.declineReason();
    }

    private static @Nullable ReplyReview review(ResultSet rs) throws SQLException {
        String state = rs.getString("reply_review");
        return state == null
                ? null
                : new ReplyReview(
                        ReplyReview.State.valueOf(state),
                        participant(rs.getObject("reviewer_id", UUID.class), rs.getString("reviewer_name")),
                        rs.getString("decline_reason"));
    }

    private static @Nullable UUID idOf(@Nullable Participant participant) {
        return participant == null ? null : participant.id().value();
    }

    private static Activity map(
            ResultSet rs, Map<UUID, List<Attachment>> attachments, Map<UUID, List<Participant>> mentions)
            throws SQLException {
        String from = rs.getString("from_value");
        String to = rs.getString("to_value");
        ActivityChange change = switch (Kind.valueOf(rs.getString("kind"))) {
            case STATUS_CHANGED ->
                new ActivityChange.StatusChanged(
                        new StatusLabel(required(rs.getString("from_status")), StatusCategory.valueOf(required(from))),
                        new StatusLabel(required(rs.getString("to_status")), StatusCategory.valueOf(required(to))));
            case ASSIGNEE_CHANGED ->
                new ActivityChange.AssigneeChanged(
                        participant(rs.getObject("from_user_id", UUID.class), rs.getString("from_name")),
                        participant(rs.getObject("to_user_id", UUID.class), rs.getString("to_name")));
            case PRIORITY_CHANGED ->
                new ActivityChange.PriorityChanged(Priority.valueOf(required(from)), Priority.valueOf(required(to)));
            case COMMENTED ->
                new ActivityChange.Commented(
                        required(rs.getString("body")),
                        rs.getBoolean("internal"),
                        attachments.getOrDefault(rs.getObject("id", UUID.class), List.of()),
                        mentions.getOrDefault(rs.getObject("id", UUID.class), List.of()),
                        instantOf(rs.getObject("edited_at", OffsetDateTime.class)),
                        rs.getBoolean("deleted"),
                        review(rs));
            case APPROVAL_DECIDED ->
                new ActivityChange.ApprovalDecided(
                        ApprovalDecision.valueOf(required(to)),
                        participant(rs.getObject("to_user_id", UUID.class), rs.getString("to_name")));
            case CHANGE_PLANNED -> new ActivityChange.ChangePlanned(ChangeRisk.valueOf(required(to)));
            case LABELS_CHANGED ->
                new ActivityChange.LabelsChanged(Labels.parse(required(from)), Labels.parse(required(to)));
            case TEAM_CHANGED -> new ActivityChange.TeamChanged(rs.getString("from_status"), rs.getString("to_status"));
            case MOVED ->
                new ActivityChange.Moved(
                        RequestKey.parse(required(from)),
                        RequestKey.parse(required(to)),
                        required(rs.getString("from_status")),
                        required(rs.getString("to_status")));
        };
        return new Activity(
                new ActivityId(rs.getObject("id", UUID.class)),
                actorOf(rs),
                change,
                rs.getObject("created_at", OffsetDateTime.class).toInstant());
    }

    private static Actor actorOf(ResultSet rs) throws SQLException {
        String rule = rs.getString("rule_name");
        String mailCopy = rs.getString("mail_copy");
        if (rule != null) {
            return new Actor.Rule(rule);
        }
        if (mailCopy != null) {
            return new Actor.MailCopy(new EmailAddress(mailCopy));
        }
        return new Actor.Person(
                new Participant(new UserId(rs.getObject("actor_id", UUID.class)), required(rs.getString("actor_name"))),
                Role.valueOf(required(rs.getString("actor_role"))).isStaff());
    }

    private static @Nullable Participant participant(@Nullable UUID id, @Nullable String name) {
        return id == null ? null : new Participant(new UserId(id), required(name));
    }

    private static String required(@Nullable String value) {
        return Objects.requireNonNull(
                value, "request_activity or request_comments row is missing a value its kind requires");
    }
}

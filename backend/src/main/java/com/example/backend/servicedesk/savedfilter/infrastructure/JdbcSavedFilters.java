package com.example.backend.servicedesk.savedfilter.infrastructure;

import com.example.backend.configuration.servicecatalog.domain.ServicePlanId;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.platform.supportdesk.domain.RequestTypeId;
import com.example.backend.platform.supportdesk.domain.SupportDeskKey;
import com.example.backend.platform.supportdesk.domain.WorkCategory;
import com.example.backend.platform.team.domain.TeamId;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.servicedesk.request.domain.AssigneeFilter;
import com.example.backend.servicedesk.request.domain.DayCount;
import com.example.backend.servicedesk.request.domain.Label;
import com.example.backend.servicedesk.request.domain.Priority;
import com.example.backend.servicedesk.request.domain.QueueFilter;
import com.example.backend.servicedesk.request.domain.QueueOrder;
import com.example.backend.servicedesk.request.domain.SlaCondition;
import com.example.backend.servicedesk.savedfilter.application.SavedFilters;
import com.example.backend.servicedesk.savedfilter.domain.SavedFilter;
import com.example.backend.servicedesk.savedfilter.domain.SavedFilterDraft;
import com.example.backend.servicedesk.savedfilter.domain.SavedFilterId;
import com.example.backend.shared.domain.ConflictException;
import com.example.backend.shared.domain.SearchTerms;
import java.sql.Array;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.Arrays;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.jspecify.annotations.Nullable;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcSavedFilters implements SavedFilters {

    private static final String SELECT = """
            SELECT f.id, f.owner_id, owner.display_name AS owner_name, f.name, f.shared,
                   f.support_desk_keys, f.request_type_ids, f.work_categories, f.statuses, f.priorities,
                   f.assignee_me, f.assignee_unassigned, f.assignee_ids, f.team_ids, f.organization_ids, f.plan_ids, f.sla, f.labels, f.search_text,
                   f.reporter_text, f.created_within_days, f.not_updated_for_days, f.queue_order
            FROM saved_queue_filters f
            JOIN users owner ON owner.id = f.owner_id
            """;

    private final JdbcClient jdbc;

    JdbcSavedFilters(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public List<SavedFilter> findVisibleTo(UserId viewer) {
        return jdbc.sql(SELECT + "WHERE f.owner_id = :viewer OR f.shared ORDER BY f.name, f.id")
                .param("viewer", viewer.value())
                .query((rs, rowNum) -> map(rs))
                .list();
    }

    @Override
    public Optional<SavedFilter> find(SavedFilterId id) {
        return jdbc.sql(SELECT + "WHERE f.id = :id")
                .param("id", id.value())
                .query((rs, rowNum) -> map(rs))
                .optional();
    }

    @Override
    public SavedFilterId insert(UserId owner, SavedFilterDraft draft) {
        try {
            return withDraft(jdbc.sql("""
                                    INSERT INTO saved_queue_filters (
                                        owner_id, name, shared, support_desk_keys, request_type_ids, work_categories, statuses, priorities,
                                        assignee_me, assignee_unassigned, assignee_ids, team_ids, organization_ids, plan_ids, sla, labels, search_text,
                                        reporter_text, created_within_days, not_updated_for_days, queue_order)
                                    VALUES (
                                        :owner, :name, :shared, :supportDesks, :types, :categories, :statuses, :priorities,
                                        :me, :unassigned, :assignees, :teams, :organizations, :plans, :sla, :labels, :text,
                                        :reporter, :createdWithin, :notUpdatedFor, :order)
                                    RETURNING id
                                    """), draft)
                    .param("owner", owner.value())
                    .query((rs, rowNum) -> new SavedFilterId(rs.getObject("id", UUID.class)))
                    .single();
        } catch (DuplicateKeyException e) {
            throw duplicateName(draft);
        }
    }

    @Override
    public void update(SavedFilterId id, SavedFilterDraft draft) {
        try {
            withDraft(jdbc.sql("""
                                    UPDATE saved_queue_filters
                                    SET name = :name, shared = :shared, support_desk_keys = :supportDesks,
                                        request_type_ids = :types, work_categories = :categories,
                                        statuses = :statuses, priorities = :priorities,
                                        assignee_me = :me, assignee_unassigned = :unassigned,
                                        assignee_ids = :assignees, team_ids = :teams, organization_ids = :organizations, plan_ids = :plans, sla = :sla, labels = :labels, search_text = :text,
                                        reporter_text = :reporter, created_within_days = :createdWithin,
                                        not_updated_for_days = :notUpdatedFor, queue_order = :order
                                    WHERE id = :id
                                    """), draft).param("id", id.value()).update();
        } catch (DuplicateKeyException e) {
            throw duplicateName(draft);
        }
    }

    @Override
    public void delete(SavedFilterId id) {
        jdbc.sql("DELETE FROM saved_queue_filters WHERE id = :id")
                .param("id", id.value())
                .update();
    }

    private static JdbcClient.StatementSpec withDraft(JdbcClient.StatementSpec statement, SavedFilterDraft draft) {
        QueueFilter filter = draft.filter();
        return statement
                .param("name", draft.name())
                .param("shared", draft.shared())
                .param(
                        "supportDesks",
                        filter.supportDesks().stream()
                                .map(SupportDeskKey::value)
                                .toArray(String[]::new))
                .param(
                        "types",
                        filter.requestTypes().stream().map(RequestTypeId::value).toArray(UUID[]::new))
                .param(
                        "categories",
                        filter.workCategories().stream().map(WorkCategory::name).toArray(String[]::new))
                .param(
                        "statuses",
                        filter.statuses().stream().map(StatusCategory::name).toArray(String[]::new))
                .param(
                        "priorities",
                        filter.priorities().stream().map(Priority::name).toArray(String[]::new))
                .param("me", filter.assignees().me())
                .param("unassigned", filter.assignees().unassigned())
                .param(
                        "assignees",
                        filter.assignees().users().stream().map(UserId::value).toArray(UUID[]::new))
                .param("teams", filter.teams().stream().map(TeamId::value).toArray(UUID[]::new))
                .param(
                        "organizations",
                        filter.organizations().stream()
                                .map(OrganizationId::value)
                                .toArray(UUID[]::new))
                .param(
                        "plans",
                        filter.plans().stream().map(ServicePlanId::value).toArray(UUID[]::new))
                .param("sla", filter.sla().name())
                .param("labels", filter.labels().stream().map(Label::value).toArray(String[]::new))
                .param("text", filter.text().query())
                .param("reporter", filter.reporter().query())
                .param("createdWithin", days(filter.createdWithin()), Types.INTEGER)
                .param("notUpdatedFor", days(filter.notUpdatedFor()), Types.INTEGER)
                .param("order", filter.order().name());
    }

    private static @Nullable Integer days(@Nullable DayCount count) {
        return count == null ? null : count.days();
    }

    private static @Nullable DayCount dayCount(ResultSet rs, String column) throws SQLException {
        int days = rs.getInt(column);
        return rs.wasNull() ? null : new DayCount(days);
    }

    private static ConflictException duplicateName(SavedFilterDraft draft) {
        return new ConflictException("you already have a saved filter named " + draft.name());
    }

    private static SavedFilter map(ResultSet rs) throws SQLException {
        QueueFilter filter = new QueueFilter(
                values(rs.getArray("support_desk_keys"), String.class, SupportDeskKey::new),
                values(rs.getArray("request_type_ids"), UUID.class, RequestTypeId::new),
                values(rs.getArray("work_categories"), String.class, WorkCategory::valueOf),
                values(rs.getArray("statuses"), String.class, StatusCategory::valueOf),
                values(rs.getArray("priorities"), String.class, Priority::valueOf),
                new AssigneeFilter(
                        rs.getBoolean("assignee_me"),
                        rs.getBoolean("assignee_unassigned"),
                        values(rs.getArray("assignee_ids"), UUID.class, UserId::new)),
                values(rs.getArray("team_ids"), UUID.class, TeamId::new),
                values(rs.getArray("organization_ids"), UUID.class, OrganizationId::new),
                values(rs.getArray("plan_ids"), UUID.class, ServicePlanId::new),
                SlaCondition.valueOf(rs.getString("sla")),
                values(rs.getArray("labels"), String.class, Label::new),
                new SearchTerms(rs.getString("search_text")),
                new SearchTerms(rs.getString("reporter_text")),
                dayCount(rs, "created_within_days"),
                dayCount(rs, "not_updated_for_days"),
                QueueOrder.valueOf(rs.getString("queue_order")));
        return new SavedFilter(
                new SavedFilterId(rs.getObject("id", UUID.class)),
                new Participant(new UserId(rs.getObject("owner_id", UUID.class)), rs.getString("owner_name")),
                new SavedFilterDraft(rs.getString("name"), rs.getBoolean("shared"), filter));
    }

    private static <R, T> Set<T> values(Array array, Class<R> type, Function<R, T> convert) throws SQLException {
        return Arrays.stream((Object[]) array.getArray())
                .map(type::cast)
                .map(convert)
                .collect(Collectors.toSet());
    }
}

package com.example.backend.integration.digest.application;

import com.example.backend.integration.digest.application.Digests.Subscription;
import com.example.backend.integration.digest.domain.DigestLetter;
import com.example.backend.integration.digest.domain.DigestLine;
import com.example.backend.integration.digest.domain.DigestSection;
import com.example.backend.integration.digest.domain.DigestSetting;
import com.example.backend.integration.digest.domain.DigestWindow;
import com.example.backend.integration.digest.domain.SlaMark;
import com.example.backend.integration.notification.application.Outbox;
import com.example.backend.integration.notification.domain.Mail;
import com.example.backend.platform.department.application.DepartmentCalendars;
import com.example.backend.platform.department.application.Departments;
import com.example.backend.platform.department.domain.BusinessCalendar;
import com.example.backend.platform.department.domain.Department;
import com.example.backend.platform.identity.application.UserAccount;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.application.ItServiceHandlers;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.team.application.Teams;
import com.example.backend.platform.team.domain.Team;
import com.example.backend.platform.team.domain.TeamId;
import com.example.backend.platform.workflow.domain.StatusCategory;
import com.example.backend.servicedesk.request.application.ServiceRequests;
import com.example.backend.servicedesk.request.application.SlaClocks;
import com.example.backend.servicedesk.request.domain.AssigneeFilter;
import com.example.backend.servicedesk.request.domain.QueueFilter;
import com.example.backend.servicedesk.request.domain.QueueOrder;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.servicedesk.request.domain.SlaClock;
import com.example.backend.servicedesk.request.domain.SlaCondition;
import com.example.backend.shared.application.SiteLinks;
import com.example.backend.shared.domain.SearchTerms;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Predicate;
import java.util.stream.Collectors;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

@Component
public class DigestClock {

    private static final UserId NOBODY = new UserId(new UUID(0, 0));
    private static final Set<StatusCategory> OPEN = Arrays.stream(StatusCategory.values())
            .filter(StatusCategory::isOpen)
            .collect(Collectors.toUnmodifiableSet());

    private final Digests digests;
    private final Users users;
    private final Teams teams;
    private final Departments departments;
    private final DepartmentCalendars calendars;
    private final ItServiceHandlers handlers;
    private final ServiceRequests requests;
    private final SlaClocks meter;
    private final Outbox outbox;
    private final SiteLinks site;
    private final TransactionTemplate transactions;
    private final Clock clock;

    DigestClock(
            Digests digests,
            Users users,
            Teams teams,
            Departments departments,
            DepartmentCalendars calendars,
            ItServiceHandlers handlers,
            ServiceRequests requests,
            SlaClocks meter,
            Outbox outbox,
            SiteLinks site,
            TransactionTemplate transactions,
            Clock clock) {
        this.digests = digests;
        this.users = users;
        this.teams = teams;
        this.departments = departments;
        this.calendars = calendars;
        this.handlers = handlers;
        this.requests = requests;
        this.meter = meter;
        this.outbox = outbox;
        this.site = site;
        this.transactions = transactions;
        this.clock = clock;
    }

    @Scheduled(cron = "${app.digest.schedule}", zone = "Asia/Tokyo")
    public void tick() {
        ZoneId zone = BusinessCalendar.standard().zone();
        LocalDateTime now = LocalDateTime.now(clock.withZone(zone));
        for (Subscription subscription : transactions.execute(status -> digests.subscriptions())) {
            transactions.executeWithoutResult(status -> sendToStaff(subscription, now));
        }
        for (Team team : transactions.execute(status -> teams.findWithDigestAddress())) {
            transactions.executeWithoutResult(status -> sendToTeam(team, now));
        }
    }

    private void sendToStaff(Subscription subscription, LocalDateTime now) {
        UserAccount account = users.findAccountById(subscription.staff()).orElse(null);
        if (account == null || account.deactivated() || !account.user().role().isStaff()) {
            return;
        }
        User staff = account.user();
        List<Department> own = departments.findAll().stream()
                .filter(department -> department.hasMember(staff.id()))
                .toList();
        Predicate<LocalDate> workingDay = own.isEmpty()
                ? BusinessCalendar.standard()::isWorkingDay
                : day -> own.stream()
                        .anyMatch(department -> calendars.find(department.id()).isWorkingDay(day));
        DigestSetting setting = subscription.setting();
        if (!DigestWindow.isOpen(setting.sendAt(), now, workingDay) || !digests.claim(staff.id(), now.toLocalDate())) {
            return;
        }
        Set<ItServiceKey> closed = staff.role() == Role.AGENT ? handlers.closedTo(staff.id()) : Set.of();
        Set<TeamId> teamIds =
                teams.findByMember(staff.id()).stream().map(Team::id).collect(Collectors.toSet());
        List<ServiceRequest> assigned = setting.assigned() || setting.sla()
                ? open(staff.id(), new AssigneeFilter(true, false, Set.of()), Set.of(), closed)
                : List.of();
        List<ServiceRequest> unassigned = (setting.teamUnassigned() || setting.sla()) && !teamIds.isEmpty()
                ? open(staff.id(), new AssigneeFilter(false, true, Set.of()), teamIds, closed)
                : List.of();
        List<ServiceRequest> both = new ArrayList<>(assigned);
        both.addAll(unassigned);
        Map<RequestKey, SlaMark> marks = marks(both);
        List<DigestLine> attention = setting.sla() ? attention(both, marks) : List.of();
        List<DigestSection> sections = new ArrayList<>();
        sections.add(new DigestSection("SLA の期限を過ぎた・近い依頼", attention));
        if (setting.assigned()) {
            sections.add(new DigestSection("自分の担当", lines(assigned, marks, attention)));
        }
        if (setting.teamUnassigned()) {
            sections.add(new DigestSection("チームの未割り当て", lines(unassigned, marks, attention)));
        }
        send(staff.email(), staff.displayName() + " さん", now, sections);
    }

    private void sendToTeam(Team team, LocalDateTime now) {
        EmailAddress address = team.digestAddress();
        BusinessCalendar calendar = calendars.find(team.department());
        if (address == null
                || !DigestWindow.isOpen(DigestWindow.TEAM_SEND_AT, now, calendar::isWorkingDay)
                || !digests.claim(team.id(), now.toLocalDate())) {
            return;
        }
        Set<TeamId> own = Set.of(team.id());
        List<ServiceRequest> unassigned = open(NOBODY, new AssigneeFilter(false, true, Set.of()), own, Set.of());
        List<ServiceRequest> all = open(NOBODY, new AssigneeFilter(false, false, Set.of()), own, Set.of());
        Map<RequestKey, SlaMark> marks = marks(all);
        List<DigestLine> attention = attention(all, marks);
        send(
                address,
                "チーム「" + team.name() + "」の皆さま",
                now,
                List.of(
                        new DigestSection("SLA の期限を過ぎた・近い依頼", attention),
                        new DigestSection("チームの未割り当て", lines(unassigned, marks, attention))));
    }

    private void send(EmailAddress to, String addressee, LocalDateTime now, List<DigestSection> sections) {
        DigestLetter.of(addressee, now.toLocalDate(), sections, site.link(""))
                .ifPresent(letter -> outbox.send(new Mail(to, null, letter.subject(), letter.body())));
    }

    private List<ServiceRequest> open(
            UserId viewer, AssigneeFilter assignees, Set<TeamId> teamIds, Set<ItServiceKey> closed) {
        return requests.findQueue(
                new QueueFilter(
                        Set.of(),
                        Set.of(),
                        Set.of(),
                        OPEN,
                        Set.of(),
                        assignees,
                        teamIds,
                        Set.of(),
                        Set.of(),
                        SlaCondition.ANY,
                        Set.of(),
                        new SearchTerms(""),
                        new SearchTerms(""),
                        null,
                        null,
                        QueueOrder.OLDEST),
                viewer,
                closed,
                null);
    }

    private Map<RequestKey, SlaMark> marks(List<ServiceRequest> found) {
        Map<RequestKey, List<SlaClock>> clocks = meter.measure(found);
        return found.stream()
                .collect(Collectors.toMap(
                        ServiceRequest::key,
                        request -> SlaMark.of(clocks.getOrDefault(request.key(), List.of())),
                        (first, second) -> first));
    }

    private static List<DigestLine> attention(List<ServiceRequest> found, Map<RequestKey, SlaMark> marks) {
        return lines(found, marks, List.of()).stream()
                .filter(line -> line.mark().needsAttention())
                .sorted(Comparator.comparing(DigestLine::mark))
                .toList();
    }

    private static List<DigestLine> lines(
            List<ServiceRequest> found, Map<RequestKey, SlaMark> marks, List<DigestLine> shown) {
        Set<RequestKey> already = shown.stream().map(DigestLine::key).collect(Collectors.toSet());
        return found.stream()
                .filter(request -> !already.contains(request.key()))
                .map(request -> new DigestLine(
                        request.key(), request.content().summary(), marks.getOrDefault(request.key(), SlaMark.NONE)))
                .toList();
    }
}

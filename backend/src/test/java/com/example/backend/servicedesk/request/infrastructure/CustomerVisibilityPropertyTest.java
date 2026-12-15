package com.example.backend.servicedesk.request.infrastructure;

import static org.assertj.core.api.Assertions.assertThat;

import com.example.backend.Requirement;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Participant;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.Memberships;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.servicedesk.request.domain.CustomerRequestFilter;
import com.example.backend.servicedesk.request.domain.CustomerRequestPage;
import com.example.backend.servicedesk.request.domain.PendingApproval;
import com.example.backend.servicedesk.request.domain.RequestKey;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.domain.SearchTerms;
import java.time.Clock;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import net.jqwik.api.Arbitraries;
import net.jqwik.api.Arbitrary;
import net.jqwik.api.Combinators;
import net.jqwik.api.EdgeCasesMode;
import net.jqwik.api.ForAll;
import net.jqwik.api.Property;
import net.jqwik.api.Provide;
import net.jqwik.api.lifecycle.AfterContainer;
import net.jqwik.api.lifecycle.BeforeContainer;
import org.flywaydb.core.Flyway;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.jdbc.datasource.SingleConnectionDataSource;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.DockerImageName;
import tools.jackson.databind.json.JsonMapper;

class CustomerVisibilityPropertyTest {

    private static final int COMPANIES = 2;
    private static final int ORGANIZATIONS = 3;
    private static final int CUSTOMERS = 4;
    private static final AtomicInteger SERVICE_KEYS = new AtomicInteger();

    private static final PostgreSQLContainer POSTGRES =
            new PostgreSQLContainer(DockerImageName.parse("postgres:18.7-alpine"));
    private static final SingleConnectionDataSource DATA_SOURCE = new SingleConnectionDataSource();
    private static final JdbcClient JDBC = JdbcClient.create(DATA_SOURCE);

    record Shared(boolean withCompany, int party) {}

    record RequestSpec(
            int reporter,
            Set<Integer> participants,
            @Nullable Shared shared) {}

    record World(List<Integer> companyOf, List<Set<Integer>> memberships, List<RequestSpec> requests) {

        boolean sees(int customer, RequestSpec request) {
            Shared shared = request.shared();
            return request.reporter() == customer
                    || takesPart(customer, request)
                    || (shared != null && reaches(shared, memberships.get(customer)));
        }

        boolean takesPart(int customer, RequestSpec request) {
            return request.participants().contains(customer) && sharesACompany(customer, request.reporter());
        }

        private boolean sharesACompany(int customer, int other) {
            Set<Integer> companies = companiesOf(other);
            return companiesOf(customer).stream().anyMatch(companies::contains);
        }

        private Set<Integer> companiesOf(int customer) {
            return memberships.get(customer).stream().map(companyOf::get).collect(Collectors.toSet());
        }

        private boolean reaches(Shared shared, Set<Integer> organizations) {
            return shared.withCompany()
                    ? organizations.stream().anyMatch(o -> companyOf.get(o) == shared.party())
                    : organizations.contains(shared.party());
        }

        boolean involves(int customer, RequestSpec request) {
            return request.reporter() == customer || takesPart(customer, request);
        }

        boolean sharedWith(int customer, RequestSpec request) {
            Shared shared = request.shared();
            return shared != null && reaches(shared, memberships.get(customer));
        }

        Set<Integer> seenBy(int customer) {
            return IntStream.range(0, requests.size())
                    .filter(r -> sees(customer, requests.get(r)))
                    .boxed()
                    .collect(Collectors.toSet());
        }
    }

    record Person(boolean staff, boolean active, int delegate, int company) {}

    record ApproverSpec(int person, boolean approved, boolean byDelegate) {}

    record ApprovalSpec(int reporter, boolean current, List<ApproverSpec> approvers) {

        List<ApproverSpec> decidingWith(List<Person> people) {
            Person reporting = people.get(reporter);
            return approvers.stream()
                    .filter(a -> {
                        Person approver = people.get(a.person());
                        return approver.staff()
                                || reporting.staff()
                                || (approver.company() >= 0 && reporting.company() == approver.company());
                    })
                    .toList();
        }

        Set<Integer> voters(List<Person> people) {
            return decidingWith(people).stream()
                    .filter(ApproverSpec::approved)
                    .map(a -> a.byDelegate() && people.get(a.person()).delegate() >= 0
                            ? people.get(a.person()).delegate()
                            : a.person())
                    .collect(Collectors.toSet());
        }
    }

    record ApprovalWorld(List<Person> people, List<ApprovalSpec> requests) {

        int activeDelegateOf(int approver) {
            int delegate = people.get(approver).delegate();
            return delegate >= 0
                            && people.get(delegate).staff()
                            && people.get(delegate).active()
                    ? delegate
                    : -1;
        }

        boolean involves(int person, ApprovalSpec request) {
            return request.current()
                    && request.decidingWith(people).stream()
                            .anyMatch(a -> a.person() == person || activeDelegateOf(a.person()) == person);
        }

        boolean awaits(int person, ApprovalSpec request) {
            if (!request.current() || request.voters(people).contains(person)) {
                return false;
            }
            List<ApproverSpec> deciding = request.decidingWith(people);
            boolean approver = deciding.stream().anyMatch(a -> a.person() == person);
            return deciding.stream()
                    .filter(a -> !a.approved())
                    .anyMatch(a -> approver ? a.person() == person : activeDelegateOf(a.person()) == person);
        }

        boolean sees(int person, ApprovalSpec request) {
            return people.get(person).staff() || request.reporter() == person || involves(person, request);
        }
    }

    record Ids(
            List<CustomerCompanyId> companies,
            List<OrganizationId> organizations,
            List<User> customers,
            List<RequestKey> requests) {}

    @BeforeContainer
    static void startDatabase() {
        POSTGRES.start();
        Flyway.configure()
                .dataSource(POSTGRES.getJdbcUrl(), POSTGRES.getUsername(), POSTGRES.getPassword())
                .placeholders(Map.of("appDatabaseUser", "app_user", "appDatabasePassword", "app_user"))
                .load()
                .migrate();
        DATA_SOURCE.setSuppressClose(true);
        DATA_SOURCE.setUrl(POSTGRES.getJdbcUrl());
        DATA_SOURCE.setUsername("app_user");
        DATA_SOURCE.setPassword("app_user");
    }

    @AfterContainer
    static void stopDatabase() {
        DATA_SOURCE.destroy();
        POSTGRES.stop();
    }

    @Property(seed = "20261212", tries = 100, edgeCases = EdgeCasesMode.NONE)
    @Requirement(id = "I1", value = "お客様は、自分の依頼と、組織や顧客企業に共有された依頼だけを見られ、ほかの組織の依頼は読むことも変えることもできない")
    void aCustomerSeesExactlyTheRequestsTheRulesShowThem(@ForAll("worlds") World world) {
        Ids ids = insert(world);
        JdbcServiceRequests requests =
                new JdbcServiceRequests(JDBC, JsonMapper.builder().build(), Clock.systemUTC());

        for (int customer = 0; customer < CUSTOMERS; customer++) {
            User viewer = ids.customers().get(customer);
            Set<RequestKey> expected =
                    world.seenBy(customer).stream().map(ids.requests()::get).collect(Collectors.toSet());
            assertThat(requests.findVisibleToCustomer(viewer.id()).stream()
                            .map(ServiceRequest::key)
                            .filter(ids.requests()::contains)
                            .collect(Collectors.toSet()))
                    .as("requests listed for customer %d", customer)
                    .isEqualTo(expected);
            Memberships memberships = membershipsOf(world, customer, ids);
            for (int request = 0; request < ids.requests().size(); request++) {
                RequestKey key = ids.requests().get(request);
                assertThat(requests.findByKey(key).orElseThrow().isVisibleTo(viewer, memberships))
                        .as("customer %d may open request %d", customer, request)
                        .isEqualTo(expected.contains(key));
            }
        }
    }

    @Property(seed = "20261216", tries = 100, edgeCases = EdgeCasesMode.NONE)
    @Requirement(id = "R68-3-2")
    void aCustomerFindsInEachViewTheRequestsTheRulesPutThere(@ForAll("worlds") World world) {
        Ids ids = insert(world);
        JdbcServiceRequests requests =
                new JdbcServiceRequests(JDBC, JsonMapper.builder().build(), Clock.systemUTC());

        for (int customer = 0; customer < CUSTOMERS; customer++) {
            int viewer = customer;
            Set<Integer> mine = IntStream.range(0, world.requests().size())
                    .filter(r -> world.involves(viewer, world.requests().get(r)))
                    .boxed()
                    .collect(Collectors.toSet());
            Set<Integer> shared = IntStream.range(0, world.requests().size())
                    .filter(r -> world.sharedWith(viewer, world.requests().get(r)))
                    .boxed()
                    .collect(Collectors.toSet());
            Map<UUID, Integer> groups = shared.stream()
                    .map(r -> partyOf(
                            Objects.requireNonNull(world.requests().get(r).shared()), ids))
                    .collect(Collectors.toMap(party -> party, party -> 1, Integer::sum));
            UserId id = ids.customers().get(customer).id();

            CustomerRequestPage minePage = requests.findForCustomer(id, everything(CustomerRequestFilter.View.MINE));
            CustomerRequestPage sharedPage =
                    requests.findForCustomer(id, everything(CustomerRequestFilter.View.ORGANIZATION));

            assertThat(keysOf(minePage)).as("mine of customer %d", customer).isEqualTo(keysAt(mine, ids));
            assertThat(keysOf(sharedPage))
                    .as("shared with customer %d", customer)
                    .isEqualTo(keysAt(shared, ids));
            assertThat(minePage.counts())
                    .as("counts of customer %d", customer)
                    .isEqualTo(new CustomerRequestPage.Counts(
                            mine.size(), shared.size(), mine.size(), mine.size(), 0, groups));
        }
    }

    private static CustomerRequestFilter everything(CustomerRequestFilter.View view) {
        return new CustomerRequestFilter(
                view, null, CustomerRequestFilter.Progress.ALL, SearchTerms.none(), CustomerRequestFilter.MAX_LIMIT);
    }

    private static UUID partyOf(Shared shared, Ids ids) {
        return shared.withCompany()
                ? ids.companies().get(shared.party()).value()
                : ids.organizations().get(shared.party()).value();
    }

    private static Set<RequestKey> keysOf(CustomerRequestPage page) {
        return page.requests().stream().map(ServiceRequest::key).collect(Collectors.toSet());
    }

    private static Set<RequestKey> keysAt(Set<Integer> requests, Ids ids) {
        return requests.stream().map(ids.requests()::get).collect(Collectors.toSet());
    }

    @Property(seed = "20261214", tries = 100, edgeCases = EdgeCasesMode.NONE)
    @Requirement(id = "I10", value = "お客様は、報告者と同じ顧客企業にいる間だけ、参加者として依頼を見て知らせを受け、承認者に加えられる")
    void aCustomerTakesPartOnlyWhileInTheReportersCompany(@ForAll("worlds") World world) {
        Ids ids = insert(world);
        JdbcServiceRequests requests =
                new JdbcServiceRequests(JDBC, JsonMapper.builder().build(), Clock.systemUTC());

        for (int request = 0; request < ids.requests().size(); request++) {
            RequestSpec spec = world.requests().get(request);
            RequestKey key = ids.requests().get(request);
            ServiceRequest found = requests.findByKey(key).orElseThrow();
            assertThat(found.participants().stream().map(Participant::id).collect(Collectors.toSet()))
                    .as("participants of request %d", request)
                    .isEqualTo(spec.participants().stream()
                            .filter(customer -> world.takesPart(customer, spec))
                            .map(customer -> ids.customers().get(customer).id())
                            .collect(Collectors.toSet()));
            for (int customer : spec.participants()) {
                User viewer = ids.customers().get(customer);
                boolean sees = world.sees(customer, spec);
                assertThat(found.isVisibleTo(viewer, membershipsOf(world, customer, ids)))
                        .as("participant %d may open request %d", customer, request)
                        .isEqualTo(sees);
                assertThat(requests.findVisibleToCustomer(viewer.id()).stream()
                                .map(ServiceRequest::key)
                                .anyMatch(key::equals))
                        .as("request %d listed for participant %d", request, customer)
                        .isEqualTo(sees);
            }
        }
    }

    @Property(seed = "20261213", tries = 100, edgeCases = EdgeCasesMode.NONE)
    @Requirement(id = "I2", value = "承認者とその代理人は、自分が承認するはずの依頼だけを見て、承認を待つ")
    void approversAndTheirDelegatesSeeAndAwaitExactlyTheRequestsTheRulesSay(
            @ForAll("approvalWorlds") ApprovalWorld world) {
        List<User> people = new ArrayList<>();
        List<RequestKey> keys = insert(world, people);
        JdbcServiceRequests requests =
                new JdbcServiceRequests(JDBC, JsonMapper.builder().build(), Clock.systemUTC());

        for (int person = 0; person < people.size(); person++) {
            User viewer = people.get(person);
            int index = person;
            Set<RequestKey> awaited = IntStream.range(0, keys.size())
                    .filter(r -> world.awaits(index, world.requests().get(r)))
                    .mapToObj(keys::get)
                    .collect(Collectors.toSet());
            assertThat(requests.findAwaitingApproval(viewer.id()).stream()
                            .map(ServiceRequest::key)
                            .filter(keys::contains)
                            .collect(Collectors.toSet()))
                    .as("requests awaiting person %d", person)
                    .isEqualTo(awaited);
            for (int request = 0; request < keys.size(); request++) {
                ServiceRequest found = requests.findByKey(keys.get(request)).orElseThrow();
                PendingApproval approval = found.approval();
                assertThat(approval != null && approval.awaits(viewer))
                        .as("request %d awaits person %d", request, person)
                        .isEqualTo(awaited.contains(keys.get(request)));
                assertThat(found.isVisibleTo(viewer, Memberships.NONE))
                        .as("person %d may open request %d", person, request)
                        .isEqualTo(world.sees(person, world.requests().get(request)));
            }
        }
    }

    @Provide
    Arbitrary<ApprovalWorld> approvalWorlds() {
        int size = 5;
        Arbitrary<Person> people = Combinators.combine(
                        Arbitraries.of(true, false),
                        Arbitraries.of(true, true, false),
                        Arbitraries.integers().between(-1, size - 1),
                        Arbitraries.integers().between(-1, COMPANIES - 1))
                .as(Person::new);
        Arbitrary<ApproverSpec> approvers = Combinators.combine(
                        Arbitraries.integers().between(0, size - 1),
                        Arbitraries.of(true, false),
                        Arbitraries.of(true, false))
                .as(ApproverSpec::new);
        Arbitrary<ApprovalSpec> requests = Combinators.combine(
                        Arbitraries.integers().between(0, size - 1),
                        Arbitraries.of(true, true, false),
                        approvers.list().ofMinSize(1).ofMaxSize(3).uniqueElements(ApproverSpec::person))
                .as(ApprovalSpec::new);
        return Combinators.combine(
                        people.list().ofSize(size), requests.list().ofMinSize(1).ofMaxSize(4))
                .as((chosen, specs) -> new ApprovalWorld(
                        IntStream.range(0, size)
                                .mapToObj(i -> chosen.get(i).delegate() == i
                                        ? new Person(
                                                chosen.get(i).staff(),
                                                chosen.get(i).active(),
                                                -1,
                                                chosen.get(i).company())
                                        : chosen.get(i))
                                .toList(),
                        specs));
    }

    @Provide
    Arbitrary<World> worlds() {
        Arbitrary<Integer> customers = Arbitraries.integers().between(0, CUSTOMERS - 1);
        Arbitrary<Shared> shared = Combinators.combine(
                        Arbitraries.of(true, false), Arbitraries.integers().between(0, ORGANIZATIONS - 1))
                .as((withCompany, party) -> new Shared(withCompany, withCompany ? party % COMPANIES : party));
        Arbitrary<RequestSpec> requests = Combinators.combine(
                        customers, customers.set().ofMaxSize(2), shared.injectNull(0.4))
                .as(RequestSpec::new);
        return Combinators.combine(
                        Arbitraries.integers().between(0, COMPANIES - 1).list().ofSize(ORGANIZATIONS),
                        Arbitraries.integers()
                                .between(0, ORGANIZATIONS - 1)
                                .set()
                                .ofMaxSize(2)
                                .list()
                                .ofSize(CUSTOMERS),
                        requests.list().ofMinSize(1).ofMaxSize(5))
                .as(World::new);
    }

    private static Memberships membershipsOf(World world, int customer, Ids ids) {
        Set<Integer> organizations = world.memberships().get(customer);
        return new Memberships(
                organizations.stream().map(ids.organizations()::get).collect(Collectors.toSet()),
                organizations.stream()
                        .map(o -> ids.companies().get(world.companyOf().get(o)))
                        .collect(Collectors.toSet()));
    }

    private static Ids insert(World world) {
        String key = "V" + Integer.toString(SERVICE_KEYS.incrementAndGet(), 36).toUpperCase(Locale.ROOT);
        UUID service = JDBC.sql(
                        "INSERT INTO services (key, name, department_id) VALUES (:key, :name, :department) RETURNING id")
                .param("key", key)
                .param("name", UUID.randomUUID().toString())
                .param("department", insertNamed("departments"))
                .query(UUID.class)
                .single();
        UUID status = JDBC.sql("""
                        INSERT INTO workflow_statuses (service_id, name, category, position)
                        VALUES (:service, 'open', 'WAITING_FOR_SUPPORT', 0) RETURNING id
                        """).param("service", service).query(UUID.class).single();
        List<CustomerCompanyId> companies = IntStream.range(0, COMPANIES)
                .mapToObj(c -> new CustomerCompanyId(insertNamed("customer_companies")))
                .toList();
        List<OrganizationId> organizations = world.companyOf().stream()
                .map(company -> new OrganizationId(
                        JDBC.sql("INSERT INTO organizations (name, company_id) VALUES (:name, :company) RETURNING id")
                                .param("name", UUID.randomUUID().toString())
                                .param("company", companies.get(company).value())
                                .query(UUID.class)
                                .single()))
                .toList();
        List<User> customers = new ArrayList<>();
        for (int customer = 0; customer < CUSTOMERS; customer++) {
            EmailAddress email = new EmailAddress(UUID.randomUUID() + "@example.com");
            UUID id = JDBC.sql("""
                            INSERT INTO users (email, display_name, role) VALUES (:email, 'customer', 'CUSTOMER')
                            RETURNING id
                            """)
                    .param("email", email.value())
                    .query(UUID.class)
                    .single();
            customers.add(new User(new UserId(id), email, "customer", Role.CUSTOMER));
            for (int organization : world.memberships().get(customer)) {
                JDBC.sql("INSERT INTO organization_members (organization_id, user_id) VALUES (:organization, :user)")
                        .param("organization", organizations.get(organization).value())
                        .param("user", id)
                        .update();
            }
        }
        List<RequestKey> requests = new ArrayList<>();
        for (int index = 0; index < world.requests().size(); index++) {
            RequestSpec spec = world.requests().get(index);
            Shared shared = spec.shared();
            UUID id = JDBC.sql("""
                            INSERT INTO service_requests (service_id, number, request_type_name, summary, reporter_id,
                                status_id, shared_with, shared_with_company)
                            VALUES (:service, :number, 'type', 'summary', :reporter, :status, :organization, :company)
                            RETURNING id
                            """)
                    .param("service", service)
                    .param("number", index + 1)
                    .param("reporter", customers.get(spec.reporter()).id().value())
                    .param("status", status)
                    .param(
                            "organization",
                            shared != null && !shared.withCompany()
                                    ? organizations.get(shared.party()).value()
                                    : null)
                    .param(
                            "company",
                            shared != null && shared.withCompany()
                                    ? companies.get(shared.party()).value()
                                    : null)
                    .query(UUID.class)
                    .single();
            for (int participant : spec.participants()) {
                JDBC.sql("INSERT INTO request_participants (request_id, user_id) VALUES (:request, :user)")
                        .param("request", id)
                        .param("user", customers.get(participant).id().value())
                        .update();
            }
            requests.add(RequestKey.parse(key + "-" + (index + 1)));
        }
        return new Ids(companies, organizations, customers, requests);
    }

    private static List<RequestKey> insert(ApprovalWorld world, List<User> people) {
        String key = "A" + Integer.toString(SERVICE_KEYS.incrementAndGet(), 36).toUpperCase(Locale.ROOT);
        UUID service = JDBC.sql(
                        "INSERT INTO services (key, name, department_id) VALUES (:key, :name, :department) RETURNING id")
                .param("key", key)
                .param("name", UUID.randomUUID().toString())
                .param("department", insertNamed("departments"))
                .query(UUID.class)
                .single();
        List<UUID> statuses = IntStream.range(0, 4)
                .mapToObj(position -> JDBC.sql("""
                                INSERT INTO workflow_statuses (service_id, name, category, position)
                                VALUES (:service, :name, 'WAITING_FOR_SUPPORT', :position) RETURNING id
                                """)
                        .param("service", service)
                        .param("name", "status " + position)
                        .param("position", position)
                        .query(UUID.class)
                        .single())
                .toList();
        for (Person person : world.people()) {
            EmailAddress email = new EmailAddress(UUID.randomUUID() + "@example.com");
            Role role = person.staff() ? Role.AGENT : Role.CUSTOMER;
            UUID id = JDBC.sql("""
                            INSERT INTO users (email, display_name, role, deactivated_at)
                            VALUES (:email, 'person', :role, CASE WHEN :active THEN NULL ELSE now() END) RETURNING id
                            """)
                    .param("email", email.value())
                    .param("role", role.name())
                    .param("active", person.active())
                    .query(UUID.class)
                    .single();
            people.add(new User(new UserId(id), email, "person", role));
        }
        List<UUID> companies = IntStream.range(0, COMPANIES)
                .mapToObj(company -> JDBC.sql("""
                                WITH company AS (
                                    INSERT INTO customer_companies (name) VALUES (:name) RETURNING id)
                                INSERT INTO organizations (name, company_id) SELECT :name, id FROM company
                                RETURNING id
                                """)
                        .param("name", UUID.randomUUID().toString())
                        .query(UUID.class)
                        .single())
                .toList();
        for (int person = 0; person < people.size(); person++) {
            Person spec = world.people().get(person);
            if (!spec.staff() && spec.company() >= 0) {
                JDBC.sql("INSERT INTO organization_members (organization_id, user_id) VALUES (:organization, :user)")
                        .param("organization", companies.get(spec.company()))
                        .param("user", people.get(person).id().value())
                        .update();
            }
        }
        for (int person = 0; person < people.size(); person++) {
            int delegate = world.people().get(person).delegate();
            if (delegate >= 0) {
                JDBC.sql("INSERT INTO approval_delegations (user_id, delegate_id) VALUES (:user, :delegate)")
                        .param("user", people.get(person).id().value())
                        .param("delegate", people.get(delegate).id().value())
                        .update();
            }
        }
        List<RequestKey> keys = new ArrayList<>();
        for (int index = 0; index < world.requests().size(); index++) {
            ApprovalSpec spec = world.requests().get(index);
            UUID request = JDBC.sql("""
                            INSERT INTO service_requests (service_id, number, request_type_name, summary, reporter_id,
                                status_id)
                            VALUES (:service, :number, 'type', 'summary', :reporter, :status) RETURNING id
                            """)
                    .param("service", service)
                    .param("number", index + 1)
                    .param("reporter", people.get(spec.reporter()).id().value())
                    .param("status", statuses.get(0))
                    .query(UUID.class)
                    .single();
            UUID approval = JDBC.sql("""
                            INSERT INTO request_approvals (request_id, status_id, approved_status_id,
                                declined_status_id, approvals_needed)
                            VALUES (:request, :status, :approved, :declined, :needed) RETURNING id
                            """)
                    .param("request", request)
                    .param("status", statuses.get(spec.current() ? 0 : 1))
                    .param("approved", statuses.get(2))
                    .param("declined", statuses.get(3))
                    .param("needed", spec.approvers().size())
                    .query(UUID.class)
                    .single();
            for (ApproverSpec approver : spec.approvers()) {
                int delegate = world.people().get(approver.person()).delegate();
                int decider = approver.byDelegate() && delegate >= 0 ? delegate : approver.person();
                JDBC.sql("""
                                INSERT INTO request_approval_approvers (approval_id, user_id, approved_at, decided_by)
                                VALUES (:approval, :user, CASE WHEN :approved THEN now() END,
                                    CASE WHEN :approved THEN CAST(:decider AS uuid) END)
                                """)
                        .param("approval", approval)
                        .param("user", people.get(approver.person()).id().value())
                        .param("approved", approver.approved())
                        .param("decider", people.get(decider).id().value())
                        .update();
            }
            keys.add(RequestKey.parse(key + "-" + (index + 1)));
        }
        return keys;
    }

    private static UUID insertNamed(String table) {
        return JDBC.sql("INSERT INTO " + table + " (name) VALUES (:name) RETURNING id")
                .param("name", UUID.randomUUID().toString())
                .query(UUID.class)
                .single();
    }
}

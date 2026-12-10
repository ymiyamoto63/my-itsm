package com.example.backend.platform.organization.application;

import com.example.backend.platform.identity.application.Invitation;
import com.example.backend.platform.identity.application.UserAccount;
import com.example.backend.platform.identity.application.UserAdministration;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.organization.domain.CustomerCompany;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.platform.organization.domain.CustomerCompanyName;
import com.example.backend.platform.organization.domain.CustomerImportProblem;
import com.example.backend.platform.organization.domain.CustomerImportResult;
import com.example.backend.platform.organization.domain.CustomerImportRow;
import com.example.backend.platform.organization.domain.CustomerRowProblem;
import com.example.backend.platform.organization.domain.Organization;
import com.example.backend.platform.organization.domain.OrganizationId;
import com.example.backend.platform.organization.domain.OrganizationName;
import com.example.backend.shared.application.AdminOnly;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@AdminOnly
public class CustomerImport {

    public static final int MAX_ROWS = 1_000;

    private final CustomerCompanies companies;
    private final Organizations organizations;
    private final Users users;
    private final CustomerCompanyAdministration companyAdministration;
    private final OrganizationAdministration organizationAdministration;
    private final UserAdministration userAdministration;

    public CustomerImport(
            CustomerCompanies companies,
            Organizations organizations,
            Users users,
            CustomerCompanyAdministration companyAdministration,
            OrganizationAdministration organizationAdministration,
            UserAdministration userAdministration) {
        this.companies = companies;
        this.organizations = organizations;
        this.users = users;
        this.companyAdministration = companyAdministration;
        this.organizationAdministration = organizationAdministration;
        this.userAdministration = userAdministration;
    }

    @Transactional(readOnly = true)
    public CustomerImportResult check(List<CustomerImportRow> rows) {
        return planOf(rows).result(rows.size(), false);
    }

    @Transactional
    public CustomerImportResult apply(List<CustomerImportRow> rows, User actor) {
        Plan plan = planOf(rows);
        if (!plan.problems().isEmpty()) {
            return plan.result(rows.size(), false);
        }
        Map<String, CustomerCompanyId> companyIds = new HashMap<>();
        plan.existingCompanies().forEach((key, company) -> companyIds.put(key, company.id()));
        Map<String, OrganizationId> organizationIds = new HashMap<>();
        plan.existingOrganizations()
                .forEach((key, found) ->
                        organizationIds.put(key, found.organization().id()));
        Map<EmailAddress, Invitation> invited = new HashMap<>();
        for (Step step : plan.steps()) {
            CustomerCompanyId company = companyIds.computeIfAbsent(
                    key(step.company()),
                    ignored -> companyAdministration
                            .create(new CustomerCompanyName(step.company()), actor)
                            .id());
            if (step.organization().isEmpty()) {
                continue;
            }
            OrganizationId organization = organizationIds.computeIfAbsent(
                    key(step.organization()),
                    ignored -> organizationAdministration
                            .create(new OrganizationName(step.organization()), company, actor)
                            .id());
            EmailAddress email = step.email();
            if (email != null) {
                String name = plan.invitations().get(email);
                if (name != null && !invited.containsKey(email)) {
                    invited.put(email, userAdministration.invite(email, name, Role.CUSTOMER, actor));
                }
                organizationAdministration.addMember(organization, email, actor);
            }
        }
        return plan.result(rows.size(), true);
    }

    private Plan planOf(List<CustomerImportRow> rows) {
        if (rows.size() > MAX_ROWS) {
            throw new InvalidInputException("an import has at most " + MAX_ROWS + " rows");
        }
        Map<String, CustomerCompany> existingCompanies = new HashMap<>();
        Map<String, Found> existingOrganizations = new HashMap<>();
        for (CustomerCompany company : companies.findAll()) {
            existingCompanies.put(key(company.name()), company);
            company.organizations()
                    .forEach(organization -> existingOrganizations.put(
                            key(organization.name()), new Found(organization, key(company.name()))));
        }
        Plan plan = new Plan(
                existingCompanies,
                existingOrganizations,
                new HashSet<>(),
                new HashMap<>(),
                new LinkedHashMap<>(),
                new HashSet<>(),
                new HashMap<>(),
                new HashMap<>(),
                new ArrayList<>(),
                new ArrayList<>());
        for (int index = 0; index < rows.size(); index++) {
            CustomerImportRow row = rows.get(index);
            CustomerImportProblem problem = plan(row, plan);
            if (problem != null) {
                plan.problems().add(new CustomerRowProblem(index + 1, problem));
            }
        }
        return plan;
    }

    private @Nullable CustomerImportProblem plan(CustomerImportRow row, Plan plan) {
        String company = row.company().strip();
        String organization = row.organization().strip();
        if (company.isEmpty()) {
            return CustomerImportProblem.COMPANY_MISSING;
        }
        if (company.length() > CustomerCompanyName.LIMIT) {
            return CustomerImportProblem.COMPANY_TOO_LONG;
        }
        if (organization.length() > OrganizationName.LIMIT) {
            return CustomerImportProblem.ORGANIZATION_TOO_LONG;
        }
        String owner = plan.companyOf(key(organization));
        if (!organization.isEmpty() && owner != null && !owner.equals(key(company))) {
            return CustomerImportProblem.ORGANIZATION_IN_OTHER_COMPANY;
        }
        EmailAddress email = null;
        if (!row.email().isBlank()) {
            if (organization.isEmpty()) {
                return CustomerImportProblem.ORGANIZATION_MISSING;
            }
            Optional<EmailAddress> parsed = EmailAddress.parse(row.email());
            if (parsed.isEmpty()) {
                return CustomerImportProblem.INVALID_EMAIL;
            }
            email = parsed.get();
            Optional<User> account = plan.accounts()
                    .computeIfAbsent(
                            email, address -> users.findAccountByEmail(address).map(UserAccount::user));
            if (account.isPresent() && account.get().role() != Role.CUSTOMER) {
                return CustomerImportProblem.NOT_A_CUSTOMER;
            }
            if (account.isEmpty() && !plan.invitations().containsKey(email)) {
                String name = row.name().strip();
                if (name.isEmpty()) {
                    return CustomerImportProblem.NAME_MISSING;
                }
                if (name.length() > UserAdministration.DISPLAY_NAME_LIMIT) {
                    return CustomerImportProblem.NAME_TOO_LONG;
                }
                plan.invitations().put(email, name);
            }
            boolean member = account.isPresent()
                    && existingMembersOf(key(organization), plan).contains(account.get());
            if (!member) {
                plan.memberships().add(key(organization) + "\n" + email.value());
            }
        }
        if (!plan.existingCompanies().containsKey(key(company))) {
            plan.newCompanies().add(key(company));
        }
        if (!organization.isEmpty() && owner == null) {
            plan.newOrganizations().put(key(organization), key(company));
        }
        plan.steps().add(new Step(company, organization, email));
        return null;
    }

    private List<User> existingMembersOf(String organization, Plan plan) {
        Found found = plan.existingOrganizations().get(organization);
        if (found == null) {
            return List.of();
        }
        return plan.members()
                .computeIfAbsent(
                        organization,
                        ignored ->
                                organizations.findMembers(found.organization().id()));
    }

    private static String key(String name) {
        return name.strip().toLowerCase(Locale.ROOT);
    }

    private record Found(Organization organization, String company) {}

    private record Step(
            String company, String organization, @Nullable EmailAddress email) {}

    private record Plan(
            Map<String, CustomerCompany> existingCompanies,
            Map<String, Found> existingOrganizations,
            Set<String> newCompanies,
            Map<String, String> newOrganizations,
            Map<EmailAddress, String> invitations,
            Set<String> memberships,
            Map<EmailAddress, Optional<User>> accounts,
            Map<String, List<User>> members,
            List<Step> steps,
            List<CustomerRowProblem> problems) {

        @Nullable
        String companyOf(String organization) {
            Found found = existingOrganizations.get(organization);
            return found != null ? found.company() : newOrganizations.get(organization);
        }

        CustomerImportResult result(int rows, boolean imported) {
            return new CustomerImportResult(
                    rows,
                    newCompanies.size(),
                    newOrganizations.size(),
                    invitations.size(),
                    memberships.size(),
                    imported,
                    problems);
        }
    }
}

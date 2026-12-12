package com.example.backend.servicedesk.participant.application;

import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.organization.application.CustomerCompanies;
import com.example.backend.platform.organization.application.Organizations;
import com.example.backend.servicedesk.request.domain.RequestId;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;
import org.springframework.stereotype.Component;

@Component
public class MailCopies {

    public static final int MAX_COPIES = 20;

    private final RequestMailCopies copies;
    private final Users users;
    private final CustomerCompanies companies;
    private final Organizations organizations;

    MailCopies(RequestMailCopies copies, Users users, CustomerCompanies companies, Organizations organizations) {
        this.copies = copies;
        this.users = users;
        this.companies = companies;
        this.organizations = organizations;
    }

    public List<EmailAddress> of(RequestId request) {
        return copies.find(request);
    }

    public Set<String> domainsOfTheReporter(ServiceRequest request) {
        return companies.findByMember(request.reporter().id()).stream()
                .flatMap(company -> company.organizations().stream())
                .flatMap(organization -> organizations.findMembers(organization.id()).stream())
                .filter(member -> !member.role().isStaff())
                .map(User::email)
                .map(EmailAddress::domain)
                .collect(Collectors.toSet());
    }

    public boolean mayReceive(EmailAddress email, Set<String> domains) {
        return domains.contains(email.domain())
                && users.findAccountByEmail(email).isEmpty();
    }

    public void add(RequestId request, EmailAddress email) {
        copies.add(request, email);
    }

    public boolean remove(RequestId request, EmailAddress email) {
        return copies.remove(request, email);
    }
}

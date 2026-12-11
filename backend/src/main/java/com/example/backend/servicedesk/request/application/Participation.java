package com.example.backend.servicedesk.request.application;

import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.organization.application.Organizations;
import com.example.backend.platform.organization.domain.CustomerCompanyId;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import java.util.Set;
import org.springframework.stereotype.Component;

@Component
public class Participation {

    public static final int MAX_PARTICIPANTS = 20;

    private final RequestParticipants participants;
    private final Organizations organizations;

    Participation(RequestParticipants participants, Organizations organizations) {
        this.participants = participants;
        this.organizations = organizations;
    }

    public boolean mayTakePart(ServiceRequest request, User customer, boolean servedByTheService) {
        return !customer.role().isStaff()
                && !request.isReportedBy(customer)
                && servedByTheService
                && sharesACompany(request.reporter().id(), customer.id());
    }

    public static boolean isFull(ServiceRequest request, int added) {
        return request.participants().size() + added >= MAX_PARTICIPANTS;
    }

    public void join(ServiceRequest request, User customer) {
        participants.add(request.id(), customer.id());
    }

    private boolean sharesACompany(UserId reporter, UserId added) {
        Set<CustomerCompanyId> reporterCompanies =
                organizations.membershipsOf(reporter).companies();
        return organizations.membershipsOf(added).companies().stream().anyMatch(reporterCompanies::contains);
    }
}

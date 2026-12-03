package com.example.backend.onbehalf.application;

import com.example.backend.identity.application.UserAccount;
import com.example.backend.identity.application.Users;
import com.example.backend.identity.domain.Role;
import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import com.example.backend.project.domain.FieldId;
import com.example.backend.project.domain.ProjectKey;
import com.example.backend.project.domain.RequestTypeId;
import com.example.backend.request.application.RequestPortal;
import com.example.backend.request.domain.ServiceRequest;
import com.example.backend.serviceaccount.application.ServiceAccountSelection;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.tenant.application.CurrentServiceAccounts;
import com.example.backend.tenant.application.CurrentServiceAccounts.Visibility;
import com.example.backend.tenant.domain.ServiceAccountId;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class BehalfRequests {

    public static final int CUSTOMER_LIMIT = 20;

    private final Users users;
    private final RequestPortal portal;
    private final ServiceAccountSelection serviceAccounts;

    public BehalfRequests(Users users, RequestPortal portal, ServiceAccountSelection serviceAccounts) {
        this.users = users;
        this.portal = portal;
        this.serviceAccounts = serviceAccounts;
    }

    @Transactional(readOnly = true)
    public List<User> findCustomers(String text) {
        return users.searchActive(text.strip(), Role.CUSTOMER, CUSTOMER_LIMIT);
    }

    @Transactional
    public ServiceRequest submit(
            UserId customerId,
            ProjectKey project,
            RequestTypeId type,
            String summary,
            String details,
            Map<FieldId, String> values) {
        User customer = users.findAccountById(customerId)
                .filter(account -> account.user().role() == Role.CUSTOMER && !account.deactivated())
                .map(UserAccount::user)
                .orElseThrow(() -> new InvalidInputException("a request can be raised only for an active customer"));
        return portal.submit(
                customer, project, type, summary, details, values, null, List.of(), serviceAccountFor(customer));
    }

    private ServiceAccountId serviceAccountFor(User customer) {
        Visibility visibility = CurrentServiceAccounts.get().orElseThrow();
        List<ServiceAccountId> candidates = serviceAccounts.membershipsOf(customer.id()).stream()
                .filter(visibility::shows)
                .toList();
        if (candidates.isEmpty()) {
            throw new InvalidInputException("the customer belongs to no service account you work in");
        }
        Optional<ServiceAccountId> chosen = visibility.target().filter(candidates::contains);
        if (chosen.isPresent()) {
            return chosen.get();
        }
        if (candidates.size() > 1) {
            throw new InvalidInputException("choose one service account for the new record");
        }
        return candidates.getFirst();
    }
}

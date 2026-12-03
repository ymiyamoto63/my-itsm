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
        return visibility
                .target()
                .or(() -> Optional.of(serviceAccounts.homeOf(customer.id())).filter(visibility::shows))
                .orElseThrow(() -> new InvalidInputException("choose one service account for the new record"));
    }
}

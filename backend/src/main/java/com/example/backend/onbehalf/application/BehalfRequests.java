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
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.List;
import java.util.Map;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class BehalfRequests {

    public static final int CUSTOMER_LIMIT = 20;

    private final Users users;
    private final RequestPortal portal;

    public BehalfRequests(Users users, RequestPortal portal) {
        this.users = users;
        this.portal = portal;
    }

    @Transactional(readOnly = true)
    public List<User> findCustomers(String text) {
        return users.search(text.strip(), Role.CUSTOMER, CUSTOMER_LIMIT).stream()
                .filter(account -> !account.deactivated())
                .map(UserAccount::user)
                .toList();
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
        return portal.submit(customer, project, type, summary, details, values, null, List.of());
    }
}

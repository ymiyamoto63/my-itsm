package com.example.backend.servicedesk.onbehalf.application;

import com.example.backend.platform.identity.application.UserAccount;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import com.example.backend.platform.itservice.application.ItServiceReach;
import com.example.backend.platform.itservice.domain.CustomerReach;
import com.example.backend.platform.itservice.domain.FieldId;
import com.example.backend.platform.itservice.domain.ItServiceKey;
import com.example.backend.platform.itservice.domain.RequestTypeId;
import com.example.backend.servicedesk.request.application.RequestPortal;
import com.example.backend.servicedesk.request.domain.ServiceRequest;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.List;
import java.util.Map;
import java.util.Set;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class BehalfRequests {

    public static final int CUSTOMER_LIMIT = 20;

    private final Users users;
    private final RequestPortal portal;
    private final ItServiceReach reach;

    public BehalfRequests(Users users, RequestPortal portal, ItServiceReach reach) {
        this.users = users;
        this.portal = portal;
        this.reach = reach;
    }

    @Transactional(readOnly = true)
    public List<User> findCustomers(User viewer, String text) {
        CustomerReach customers = reach.customersOf(viewer);
        return customers.everyone()
                ? users.searchActive(text.strip(), Role.CUSTOMER, CUSTOMER_LIMIT)
                : users.searchActiveAmong(text.strip(), Role.CUSTOMER, customers.customers(), CUSTOMER_LIMIT);
    }

    @Transactional
    public ServiceRequest submit(
            UserId customerId,
            ItServiceKey itService,
            RequestTypeId type,
            String summary,
            String details,
            Map<FieldId, String> values) {
        User customer = users.findAccountById(customerId)
                .filter(account -> account.user().role() == Role.CUSTOMER && !account.deactivated())
                .map(UserAccount::user)
                .orElseThrow(() -> new InvalidInputException("a request can be raised only for an active customer"));
        return portal.submit(customer, itService, type, summary, details, values, null, List.of(), Set.of());
    }
}

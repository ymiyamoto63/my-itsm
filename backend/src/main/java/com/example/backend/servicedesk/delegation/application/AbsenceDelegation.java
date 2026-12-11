package com.example.backend.servicedesk.delegation.application;

import com.example.backend.platform.identity.application.UserAccount;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.servicedesk.delegation.domain.ApprovalDelegation;
import com.example.backend.shared.application.StaffOnly;
import com.example.backend.shared.domain.InvalidInputException;
import java.util.Optional;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@StaffOnly
public class AbsenceDelegation {

    private final ApprovalDelegations delegations;
    private final Users users;

    public AbsenceDelegation(ApprovalDelegations delegations, Users users) {
        this.delegations = delegations;
        this.users = users;
    }

    @Transactional(readOnly = true)
    public Optional<ApprovalDelegation> current(User user) {
        return delegations.findBy(user.id());
    }

    @Transactional
    public ApprovalDelegation delegate(User user, EmailAddress email) {
        User delegate = users.findAccountByEmail(email)
                .filter(account -> !account.deactivated())
                .map(UserAccount::user)
                .filter(found -> found.role().isStaff())
                .orElseThrow(() -> new InvalidInputException("no active staff member " + email.value()));
        if (delegate.id().equals(user.id())) {
            throw new InvalidInputException("approvals cannot be delegated to oneself");
        }
        delegations.save(user.id(), delegate.id());
        return delegations.findBy(user.id()).orElseThrow();
    }

    @Transactional
    public void clear(User user) {
        delegations.clear(user.id());
    }
}

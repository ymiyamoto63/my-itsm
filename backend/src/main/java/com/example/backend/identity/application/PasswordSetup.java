package com.example.backend.identity.application;

import com.example.backend.identity.domain.AccountStatus;
import com.example.backend.identity.domain.NewPassword;
import com.example.backend.identity.domain.SetupToken;
import com.example.backend.shared.application.Anyone;
import com.example.backend.shared.domain.NotFoundException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@Anyone
public class PasswordSetup {

    private final Users users;
    private final PasswordSetups setups;
    private final PasswordEncoder encoder;

    public PasswordSetup(Users users, PasswordSetups setups, PasswordEncoder encoder) {
        this.users = users;
        this.setups = setups;
        this.encoder = encoder;
    }

    @Transactional(readOnly = true)
    public UserAccount find(SetupToken token) {
        return accountFor(token);
    }

    @Transactional
    public void complete(SetupToken token, NewPassword password) {
        UserAccount account = accountFor(token);
        users.setPasswordHash(account.user().id(), encoder.encode(password.value()));
        setups.clear(account.user().id());
    }

    private UserAccount accountFor(SetupToken token) {
        return setups.findUser(token)
                .flatMap(users::findAccountById)
                .filter(account -> account.status() != AccountStatus.DEACTIVATED)
                .orElseThrow(() -> new NotFoundException("the link is unknown or has expired"));
    }
}

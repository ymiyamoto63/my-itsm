package com.example.backend.identity.application;

import com.example.backend.identity.domain.EmailAddress;
import java.util.Optional;

public interface UserAccounts {

    Optional<UserAccount> findByEmail(EmailAddress email);
}

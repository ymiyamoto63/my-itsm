package com.example.backend.identity.application;

import com.example.backend.identity.domain.EmailAddress;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
public class SignInService implements UserDetailsService {

    private final UserAccounts accounts;

    public SignInService(UserAccounts accounts) {
        this.accounts = accounts;
    }

    @Override
    @Transactional(readOnly = true)
    public UserDetails loadUserByUsername(String email) {
        return EmailAddress.parse(email)
                .flatMap(accounts::findByEmail)
                .map(SignedInUser::new)
                .orElseThrow(() -> new UsernameNotFoundException("no user with that email"));
    }
}

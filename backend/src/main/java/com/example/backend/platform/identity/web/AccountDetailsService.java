package com.example.backend.platform.identity.web;

import com.example.backend.platform.identity.application.SignedInUser;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.EmailAddress;
import org.springframework.security.core.userdetails.UserDetails;
import org.springframework.security.core.userdetails.UserDetailsService;
import org.springframework.security.core.userdetails.UsernameNotFoundException;
import org.springframework.stereotype.Component;

@Component
class AccountDetailsService implements UserDetailsService {

    private final Users users;

    AccountDetailsService(Users users) {
        this.users = users;
    }

    @Override
    public UserDetails loadUserByUsername(String email) {
        return EmailAddress.parse(email)
                .flatMap(users::findAccountByEmail)
                .map(SignedInUser::new)
                .orElseThrow(() -> new UsernameNotFoundException("no user with that email"));
    }
}

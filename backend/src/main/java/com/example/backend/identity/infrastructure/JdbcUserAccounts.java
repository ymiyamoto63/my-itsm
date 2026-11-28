package com.example.backend.identity.infrastructure;

import com.example.backend.identity.application.UserAccount;
import com.example.backend.identity.application.UserAccounts;
import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.identity.domain.Role;
import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcUserAccounts implements UserAccounts {

    private final JdbcClient jdbc;

    JdbcUserAccounts(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<UserAccount> findByEmail(EmailAddress email) {
        return jdbc.sql("SELECT id, email, display_name, role, password_hash FROM users WHERE email = :email")
                .param("email", email.value())
                .query((rs, rowNum) -> new UserAccount(
                        new User(
                                new UserId(rs.getObject("id", UUID.class)),
                                new EmailAddress(rs.getString("email")),
                                rs.getString("display_name"),
                                Role.valueOf(rs.getString("role"))),
                        rs.getString("password_hash")))
                .optional();
    }
}

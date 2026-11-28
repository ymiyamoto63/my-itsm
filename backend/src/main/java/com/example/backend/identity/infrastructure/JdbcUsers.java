package com.example.backend.identity.infrastructure;

import com.example.backend.identity.application.UserAccount;
import com.example.backend.identity.application.Users;
import com.example.backend.identity.domain.EmailAddress;
import com.example.backend.identity.domain.Role;
import com.example.backend.identity.domain.User;
import com.example.backend.identity.domain.UserId;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcUsers implements Users {

    private static final String SELECT = "SELECT id, email, display_name, role, password_hash FROM users ";

    private final JdbcClient jdbc;

    JdbcUsers(JdbcClient jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    public Optional<UserAccount> findAccountByEmail(EmailAddress email) {
        return jdbc.sql(SELECT + "WHERE email = :email")
                .param("email", email.value())
                .query((rs, rowNum) -> new UserAccount(user(rs), rs.getString("password_hash")))
                .optional();
    }

    @Override
    public Optional<User> findById(UserId id) {
        return jdbc.sql(SELECT + "WHERE id = :id")
                .param("id", id.value())
                .query((rs, rowNum) -> user(rs))
                .optional();
    }

    @Override
    public List<User> findByRoles(Collection<Role> roles) {
        return jdbc.sql(SELECT + "WHERE role IN (:roles) ORDER BY display_name, email")
                .param("roles", roles.stream().map(Role::name).toList())
                .query((rs, rowNum) -> user(rs))
                .list();
    }

    private static User user(ResultSet rs) throws SQLException {
        return new User(
                new UserId(rs.getObject("id", UUID.class)),
                new EmailAddress(rs.getString("email")),
                rs.getString("display_name"),
                Role.valueOf(rs.getString("role")));
    }
}

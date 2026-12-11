package com.example.backend.platform.identity.infrastructure;

import com.example.backend.platform.identity.application.Administrators;
import com.example.backend.platform.identity.application.UserAccount;
import com.example.backend.platform.identity.application.Users;
import com.example.backend.platform.identity.domain.EmailAddress;
import com.example.backend.platform.identity.domain.Role;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.platform.identity.domain.UserId;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Clock;
import java.time.OffsetDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import org.jspecify.annotations.Nullable;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;

@Repository
class JdbcUsers implements Users {

    private static final String ROLE = "CASE WHEN id = ANY(:admins) THEN 'ADMIN' ELSE role END";
    private static final String SELECT = "SELECT id, email, display_name, " + ROLE
            + " AS role, password_hash, deactivated_at IS NOT NULL AS deactivated FROM users ";

    private final JdbcClient jdbc;
    private final Administrators administrators;
    private final Clock clock;

    JdbcUsers(JdbcClient jdbc, Administrators administrators, Clock clock) {
        this.jdbc = jdbc;
        this.administrators = administrators;
        this.clock = clock;
    }

    private JdbcClient.StatementSpec select(String condition) {
        return jdbc.sql(SELECT + condition)
                .param(
                        "admins",
                        administrators.all().stream().map(UserId::value).toArray(UUID[]::new));
    }

    private static String stored(Role role) {
        return role == Role.ADMIN ? Role.AGENT.name() : role.name();
    }

    @Override
    public Optional<UserAccount> findAccountByEmail(EmailAddress email) {
        return select("WHERE email = :email")
                .param("email", email.value())
                .query((rs, rowNum) -> account(rs))
                .optional();
    }

    @Override
    public Optional<UserAccount> findAccountById(UserId id) {
        return select("WHERE id = :id")
                .param("id", id.value())
                .query((rs, rowNum) -> account(rs))
                .optional();
    }

    @Override
    public Optional<User> findById(UserId id) {
        return findAccountById(id).map(UserAccount::user);
    }

    @Override
    public List<User> findByRoles(Collection<Role> roles) {
        return select("WHERE " + ROLE + " = ANY(:roles) AND deactivated_at IS NULL ORDER BY display_name, email")
                .param("roles", roles.stream().map(Role::name).toArray(String[]::new))
                .query((rs, rowNum) -> user(rs))
                .list();
    }

    @Override
    public List<UserAccount> search(String text, @Nullable Role role, int limit) {
        return select("WHERE (:role::text IS NULL OR " + ROLE + " = :role)" + """
                          AND id <> :migration
                          AND (strpos(lower(display_name), lower(:text)) > 0 OR strpos(email, lower(:text)) > 0)
                        ORDER BY display_name, email
                        LIMIT :limit
                        """)
                .param("role", role == null ? null : role.name())
                .param("migration", UserId.MIGRATION_ACCOUNT.value())
                .param("text", text)
                .param("limit", limit)
                .query((rs, rowNum) -> account(rs))
                .list();
    }

    @Override
    public List<User> searchActive(String text, Role role, int limit) {
        return select("WHERE " + ROLE + " = :role" + """
                         AND deactivated_at IS NULL
                          AND (strpos(lower(display_name), lower(:text)) > 0 OR strpos(email, lower(:text)) > 0)
                        ORDER BY display_name, email
                        LIMIT :limit
                        """)
                .param("role", role.name())
                .param("text", text)
                .param("limit", limit)
                .query((rs, rowNum) -> account(rs).user())
                .list();
    }

    @Override
    public List<User> searchActiveAmong(String text, Role role, Set<UserId> among, int limit) {
        return select("WHERE " + ROLE + " = :role" + """
                         AND deactivated_at IS NULL AND id = ANY(:among)
                          AND (strpos(lower(display_name), lower(:text)) > 0 OR strpos(email, lower(:text)) > 0)
                        ORDER BY display_name, email
                        LIMIT :limit
                        """)
                .param("role", role.name())
                .param("among", among.stream().map(UserId::value).toArray(UUID[]::new))
                .param("text", text)
                .param("limit", limit)
                .query((rs, rowNum) -> account(rs).user())
                .list();
    }

    @Override
    public User insert(EmailAddress email, String displayName, Role role) {
        UUID id = jdbc.sql("""
                        INSERT INTO users (email, display_name, role)
                        VALUES (:email, :displayName, :role)
                        RETURNING id
                        """)
                .param("email", email.value())
                .param("displayName", displayName)
                .param("role", stored(role))
                .query(UUID.class)
                .single();
        return new User(new UserId(id), email, displayName, role);
    }

    @Override
    public void update(UserId id, String displayName, Role role) {
        jdbc.sql("UPDATE users SET display_name = :displayName, role = :role WHERE id = :id")
                .param("id", id.value())
                .param("displayName", displayName)
                .param("role", stored(role))
                .update();
    }

    @Override
    public void setDeactivated(UserId id, boolean deactivated) {
        jdbc.sql("""
                        UPDATE users
                        SET deactivated_at = CASE WHEN :deactivated THEN coalesce(deactivated_at, :now) END
                        WHERE id = :id
                        """)
                .param("now", OffsetDateTime.now(clock))
                .param("id", id.value())
                .param("deactivated", deactivated)
                .update();
    }

    @Override
    public void setPasswordHash(UserId id, String passwordHash) {
        jdbc.sql("UPDATE users SET password_hash = :hash WHERE id = :id")
                .param("id", id.value())
                .param("hash", passwordHash)
                .update();
    }

    private static UserAccount account(ResultSet rs) throws SQLException {
        return new UserAccount(user(rs), rs.getString("password_hash"), rs.getBoolean("deactivated"));
    }

    private static User user(ResultSet rs) throws SQLException {
        return new User(
                new UserId(rs.getObject("id", UUID.class)),
                new EmailAddress(rs.getString("email")),
                rs.getString("display_name"),
                Role.valueOf(rs.getString("role")));
    }
}

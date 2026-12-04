package com.example.backend.platform.identity.application;

import com.example.backend.platform.identity.domain.NewPassword;
import com.example.backend.platform.identity.domain.User;
import com.example.backend.shared.application.SignedIn;
import com.example.backend.shared.domain.InvalidInputException;
import com.example.backend.shared.domain.Text;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@SignedIn
public class AccountSettings {

    private final Users users;
    private final PasswordEncoder encoder;

    public AccountSettings(Users users, PasswordEncoder encoder) {
        this.users = users;
        this.encoder = encoder;
    }

    @Transactional
    public User rename(User user, String displayName) {
        String name = Text.required(displayName, "displayName", UserAdministration.DISPLAY_NAME_LIMIT);
        users.update(user.id(), name, user.role());
        return new User(user.id(), user.email(), name, user.role());
    }

    @Transactional
    public UserAccount changePassword(User user, String currentPassword, NewPassword password) {
        String hash =
                users.findAccountById(user.id()).map(UserAccount::passwordHash).orElseThrow();
        if (!encoder.matches(currentPassword, hash)) {
            throw new InvalidInputException("the current password is wrong");
        }
        users.setPasswordHash(user.id(), encoder.encode(password.value()));
        return users.findAccountById(user.id()).orElseThrow();
    }
}

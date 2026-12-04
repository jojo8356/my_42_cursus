package edu.school21.cinema.services;

import edu.school21.cinema.models.AccountStatus;
import edu.school21.cinema.models.User;
import edu.school21.cinema.models.UserRole;
import edu.school21.cinema.repositories.UserRepository;
import edu.school21.cinema.validation.ValidPasswordValidator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.util.Locale;

@Component
public class AdminBootstrapRunner implements ApplicationRunner {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String initialPassword;

    public AdminBootstrapRunner(UserRepository users,
                                PasswordEncoder passwordEncoder,
                                @Value("${cinema.admin.email:admin@cinema.local}") String email,
                                @Value("${cinema.admin.initial-password:}") String initialPassword) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.email = email;
        this.initialPassword = initialPassword;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (initialPassword == null || initialPassword.trim().isEmpty()) {
            return;
        }
        String normalizedEmail = email == null ? "" : email.trim().toLowerCase(Locale.ROOT);
        if (normalizedEmail.isEmpty() || !normalizedEmail.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            throw new IllegalStateException("CINEMA_ADMIN_EMAIL must be a valid email address.");
        }
        if (!new ValidPasswordValidator().isValid(initialPassword, null)) {
            throw new IllegalStateException("CINEMA_ADMIN_PASSWORD does not satisfy the password policy.");
        }
        User existing = users.findByEmailIgnoreCase(normalizedEmail).orElse(null);
        if (existing != null) {
            if (existing.getRole() != UserRole.ADMIN
                    || existing.getConfirmationStatus() != AccountStatus.CONFIRMED) {
                throw new IllegalStateException("The configured administrator email is already assigned "
                        + "to a non-administrator or unconfirmed account.");
            }
            return;
        }
        User administrator = new User("Cinema", "Administrator", normalizedEmail,
                "+1(000)0000000", passwordEncoder.encode(initialPassword), UserRole.ADMIN,
                AccountStatus.CONFIRMED, null, null);
        users.saveAndFlush(administrator);
    }
}

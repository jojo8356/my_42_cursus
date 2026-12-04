package edu.school21.cinema.services;

import edu.school21.cinema.dto.RegistrationForm;
import edu.school21.cinema.exceptions.DuplicateEmailException;
import edu.school21.cinema.exceptions.EmailDeliveryException;
import edu.school21.cinema.exceptions.ValidationException;
import edu.school21.cinema.models.AccountStatus;
import edu.school21.cinema.models.User;
import edu.school21.cinema.models.UserRole;
import edu.school21.cinema.repositories.UserRepository;
import edu.school21.cinema.validation.ValidPasswordValidator;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;
import java.util.Locale;

@Service
public class RegistrationService {
    private final UserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final ConfirmationEmailSender confirmationEmailSender;
    private final Clock clock;
    private final boolean emailConfirmationRequired;
    private final long confirmationTokenLifetimeSeconds;

    public RegistrationService(
            UserRepository users,
            PasswordEncoder passwordEncoder,
            ConfirmationEmailSender confirmationEmailSender,
            Clock clock,
            @Value("${cinema.features.email-confirmation:false}") boolean emailConfirmationRequired,
            @Value("${cinema.confirmation.token-lifetime-seconds:86400}") long confirmationTokenLifetimeSeconds) {
        if (confirmationTokenLifetimeSeconds < 1) {
            throw new IllegalArgumentException("Confirmation token lifetime must be positive.");
        }
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.confirmationEmailSender = confirmationEmailSender;
        this.clock = clock;
        this.emailConfirmationRequired = emailConfirmationRequired;
        this.confirmationTokenLifetimeSeconds = confirmationTokenLifetimeSeconds;
    }

    @Transactional
    public boolean register(RegistrationForm form, Locale locale) {
        validateForRegistration(form);
        String firstName = form.getFirstName().trim();
        String lastName = form.getLastName().trim();
        String email = form.getEmail().trim().toLowerCase(Locale.ROOT);
        String phone = form.getPhone().trim();
        if (users.existsByEmailIgnoreCase(email)) {
            throw new DuplicateEmailException();
        }

        String rawToken = emailConfirmationRequired ? ConfirmationTokens.newToken() : null;
        String tokenHash = rawToken == null ? null : ConfirmationTokens.sha256(rawToken);
        LocalDateTime now = LocalDateTime.now(clock);
        AccountStatus status = emailConfirmationRequired ? AccountStatus.NOT_CONFIRMED : AccountStatus.CONFIRMED;
        LocalDateTime expiresAt = rawToken == null ? null : now.plusSeconds(confirmationTokenLifetimeSeconds);
        User user = new User(firstName, lastName, email, phone,
                passwordEncoder.encode(form.getPassword()), UserRole.USER, status, tokenHash, expiresAt);
        try {
            users.saveAndFlush(user);
        } catch (DataIntegrityViolationException exception) {
            throw new DuplicateEmailException();
        }

        if (rawToken != null) {
            try {
                confirmationEmailSender.send(email, rawToken, locale == null ? Locale.ENGLISH : locale);
            } catch (RuntimeException exception) {
                throw new EmailDeliveryException(exception);
            }
        }
        return emailConfirmationRequired;
    }

    private static void validateForRegistration(RegistrationForm form) {
        if (form == null || blank(form.getFirstName()) || blank(form.getLastName())
                || blank(form.getEmail()) || blank(form.getPhone()) || blank(form.getPassword())
                || blank(form.getPasswordConfirmation())) {
            throw new ValidationException("All registration fields are required.");
        }
        if (!form.getPassword().equals(form.getPasswordConfirmation())) {
            throw new ValidationException("The password confirmation does not match.");
        }
        if (!new ValidPasswordValidator().isValid(form.getPassword(), null)) {
            throw new ValidationException("The password does not satisfy the password policy.");
        }
        if (form.getFirstName().trim().length() > 80 || form.getLastName().trim().length() > 80
                || form.getEmail().trim().length() > 254 || form.getPhone().trim().length() > 32) {
            throw new ValidationException("One or more registration fields exceed their maximum length.");
        }
        if (!form.getPhone().trim().matches("^\\+\\d+\\(\\d+\\)\\d+$")) {
            throw new ValidationException("The phone number must use the +code(digits)digits format.");
        }
    }

    private static boolean blank(String value) {
        return value == null || value.trim().isEmpty();
    }
}

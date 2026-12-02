package edu.school21.cinema.services;

import edu.school21.cinema.models.User;
import edu.school21.cinema.models.UserCredentials;
import edu.school21.cinema.repositories.LoginHistoryRepository;
import edu.school21.cinema.repositories.UserRepository;
import java.nio.charset.StandardCharsets;
import java.time.Instant;
import java.util.Locale;
import java.util.regex.Pattern;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.security.crypto.password.PasswordEncoder;

public class AuthenticationService {
    private static final Pattern EMAIL_PATTERN = Pattern.compile(
            "^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$");
    private static final Pattern PHONE_PATTERN = Pattern.compile("^[0-9+() .-]{6,32}$");

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final LoginHistoryRepository loginHistoryRepository;

    public AuthenticationService(UserRepository userRepository, PasswordEncoder passwordEncoder) {
        this(userRepository, passwordEncoder, null);
    }

    public AuthenticationService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                                 LoginHistoryRepository loginHistoryRepository) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.loginHistoryRepository = loginHistoryRepository;
    }

    public User register(String firstName, String lastName, String phone,
                         String email, String password) {
        String normalizedFirstName = normalizeName(firstName, "First name");
        String normalizedLastName = normalizeName(lastName, "Last name");
        String normalizedPhone = phone == null ? "" : phone.trim();
        if (!PHONE_PATTERN.matcher(normalizedPhone).matches()
                || normalizedPhone.replaceAll("\\D", "").length() < 6) {
            throw new RegistrationException("Enter a valid phone number.");
        }
        String normalizedEmail = normalizeEmail(email);
        validatePassword(password);
        String hash = passwordEncoder.encode(password);
        try {
            return userRepository.insert(normalizedFirstName, normalizedLastName,
                    normalizedPhone, normalizedEmail, hash);
        } catch (DuplicateKeyException exception) {
            throw new RegistrationException("An account with this email already exists.");
        }
    }

    public User authenticate(String email, String password) {
        return authenticate(email, password, null, false);
    }

    public User authenticate(String email, String password, String remoteAddress) {
        return authenticate(email, password, remoteAddress, true);
    }

    private User authenticate(String email, String password, String remoteAddress,
                              boolean recordHistory) {
        if (email == null || password == null || email.trim().isEmpty()) {
            return null;
        }
        String normalizedEmail = email.trim().toLowerCase(Locale.ROOT);
        UserCredentials credentials = userRepository.findCredentialsByEmail(normalizedEmail);
        if (credentials == null || !passwordEncoder.matches(password, credentials.getPasswordHash())) {
            return null;
        }
        User user = credentials.getUser();
        if (recordHistory) {
            if (loginHistoryRepository == null) {
                throw new IllegalStateException("Login history is not configured.");
            }
            loginHistoryRepository.insert(user.getId(), Instant.now(), remoteAddress);
        }
        return user;
    }

    private static String normalizeName(String value, String label) {
        String normalized = value == null ? "" : value.trim();
        if (normalized.isEmpty() || normalized.length() > 100) {
            throw new RegistrationException(label + " is required and must be at most 100 characters.");
        }
        return normalized;
    }

    private static String normalizeEmail(String value) {
        String normalized = value == null ? "" : value.trim().toLowerCase(Locale.ROOT);
        if (normalized.length() > 254 || !EMAIL_PATTERN.matcher(normalized).matches()) {
            throw new RegistrationException("Enter a valid email address.");
        }
        return normalized;
    }

    private static void validatePassword(String password) {
        if (password == null || password.length() < 8
                || password.getBytes(StandardCharsets.UTF_8).length > 72) {
            throw new RegistrationException("Password must contain 8 to 72 UTF-8 bytes.");
        }
    }
}

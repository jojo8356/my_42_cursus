package fr._42.services;

import fr._42.models.User;
import fr._42.repositories.UsersRepository;
import java.security.SecureRandom;
import java.util.Objects;
import java.util.Optional;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Qualifier;
import org.springframework.stereotype.Service;

@Service("usersService")
public final class UsersServiceImpl implements UsersService {
    private static final char[] PASSWORD_ALPHABET =
            "ABCDEFGHJKLMNPQRSTUVWXYZabcdefghijkmnopqrstuvwxyz23456789".toCharArray();
    private static final int PASSWORD_LENGTH = 16;
    private static final SecureRandom RANDOM = new SecureRandom();
    private final UsersRepository usersRepository;

    @Autowired
    public UsersServiceImpl(
            @Qualifier("usersRepositoryJdbcTemplate") UsersRepository usersRepository) {
        this.usersRepository = Objects.requireNonNull(usersRepository,
                "Users repository is required");
    }

    @Override
    public String signUp(String email) {
        if (email == null || email.isBlank()) {
            throw new IllegalArgumentException("Email is required");
        }
        Optional<User> existing = usersRepository.findByEmail(email.trim());
        if (existing.isPresent()) {
            throw new IllegalArgumentException("An account already exists for this email");
        }
        String password = generateTemporaryPassword();
        usersRepository.save(new User(null, email.trim(), password));
        return password;
    }

    private static String generateTemporaryPassword() {
        char[] password = new char[PASSWORD_LENGTH];
        for (int index = 0; index < password.length; index++) {
            password[index] = PASSWORD_ALPHABET[RANDOM.nextInt(PASSWORD_ALPHABET.length)];
        }
        return new String(password);
    }
}

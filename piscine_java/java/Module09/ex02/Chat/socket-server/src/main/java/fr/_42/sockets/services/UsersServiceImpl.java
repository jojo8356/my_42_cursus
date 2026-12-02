package fr._42.sockets.services;

import fr._42.sockets.repositories.UsersRepository;
import java.util.Objects;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

@Service
public final class UsersServiceImpl implements UsersService {
    private final UsersRepository usersRepository;
    private final PasswordEncoder passwordEncoder;

    public UsersServiceImpl(UsersRepository usersRepository, PasswordEncoder passwordEncoder) {
        this.usersRepository = Objects.requireNonNull(usersRepository);
        this.passwordEncoder = Objects.requireNonNull(passwordEncoder);
    }

    @Override
    public void signUp(String username, String password) {
        if (username == null || !username.matches("[A-Za-z0-9_.-]{3,64}")) {
            throw new IllegalArgumentException(
                    "Username must be 3-64 characters: letters, digits, dot, underscore or hyphen");
        }
        if (password == null || password.length() < 8 || password.length() > 128) {
            throw new IllegalArgumentException("Password must contain 8-128 characters");
        }
        if (usersRepository.findByUsername(username).isPresent()) {
            throw new IllegalArgumentException("Username is already registered");
        }
        usersRepository.save(username, passwordEncoder.encode(password));
    }

    @Override
    public User signIn(String username, String password) {
        if (username == null || password == null) {
            throw new IllegalArgumentException("Invalid username or password");
        }
        User user = usersRepository.findByUsername(username)
                .orElseThrow(() -> new IllegalArgumentException("Invalid username or password"));
        if (!passwordEncoder.matches(password, user.passwordHash())) {
            throw new IllegalArgumentException("Invalid username or password");
        }
        return user;
    }
}

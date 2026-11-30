package fr._42.services;

import fr._42.exceptions.AlreadyAuthenticatedException;
import fr._42.exceptions.EntityNotFoundException;
import fr._42.models.User;
import fr._42.repositories.UsersRepository;
import java.util.Objects;

public final class UsersServiceImpl {
    private final UsersRepository usersRepository;

    public UsersServiceImpl(UsersRepository usersRepository) {
        this.usersRepository = Objects.requireNonNull(usersRepository,
                "Users repository is required");
    }

    public boolean authenticate(String login, String password) {
        if (login == null || login.isBlank()) {
            throw new IllegalArgumentException("Login must not be blank");
        }
        User user = usersRepository.findByLogin(login);
        if (user == null) {
            throw new EntityNotFoundException("User not found: " + login);
        }
        if (user.isAuthenticationSuccess()) {
            throw new AlreadyAuthenticatedException(login);
        }
        if (!Objects.equals(user.getPassword(), password)) {
            return false;
        }
        user.setAuthenticationSuccess(true);
        try {
            usersRepository.update(user);
        } catch (RuntimeException failure) {
            user.setAuthenticationSuccess(false);
            throw failure;
        }
        return true;
    }
}

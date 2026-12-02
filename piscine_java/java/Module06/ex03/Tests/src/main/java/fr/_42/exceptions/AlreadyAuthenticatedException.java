package fr._42.exceptions;

public final class AlreadyAuthenticatedException extends RuntimeException {
    public AlreadyAuthenticatedException(String login) {
        super("User is already authenticated: " + login);
    }
}

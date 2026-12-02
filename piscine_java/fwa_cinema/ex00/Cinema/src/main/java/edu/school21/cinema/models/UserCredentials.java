package edu.school21.cinema.models;

public final class UserCredentials {
    private final User user;
    private final String passwordHash;

    public UserCredentials(User user, String passwordHash) {
        this.user = user;
        this.passwordHash = passwordHash;
    }

    public User getUser() {
        return user;
    }

    public String getPasswordHash() {
        return passwordHash;
    }
}

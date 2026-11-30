package fr._42.models;

import java.util.Objects;

public final class User {
    private Long id;
    private String login;
    private String password;
    private boolean authenticationSuccess;

    public User() {
    }

    public User(Long id, String login, String password,
                boolean authenticationSuccess) {
        this.id = id;
        this.login = login;
        this.password = password;
        this.authenticationSuccess = authenticationSuccess;
    }

    public Long getId() {
        return id;
    }

    public void setId(Long id) {
        this.id = id;
    }

    public String getLogin() {
        return login;
    }

    public void setLogin(String login) {
        this.login = login;
    }

    public String getPassword() {
        return password;
    }

    public void setPassword(String password) {
        this.password = password;
    }

    public boolean isAuthenticationSuccess() {
        return authenticationSuccess;
    }

    public void setAuthenticationSuccess(boolean authenticationSuccess) {
        this.authenticationSuccess = authenticationSuccess;
    }

    @Override
    public boolean equals(Object other) {
        if (this == other) {
            return true;
        }
        if (!(other instanceof User)) {
            return false;
        }
        User user = (User) other;
        return authenticationSuccess == user.authenticationSuccess
                && Objects.equals(id, user.id)
                && Objects.equals(login, user.login)
                && Objects.equals(password, user.password);
    }

    @Override
    public int hashCode() {
        return Objects.hash(id, login, password, authenticationSuccess);
    }
}

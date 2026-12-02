package edu.school21.cinema.models;

import java.io.Serializable;

public final class User implements Serializable {
    private static final long serialVersionUID = 1L;
    public static final String SESSION_ATTRIBUTE = "user";

    private final long id;
    private final String firstName;
    private final String lastName;
    private final String phone;
    private final String email;

    public User(long id, String firstName, String lastName, String phone, String email) {
        this.id = id;
        this.firstName = firstName;
        this.lastName = lastName;
        this.phone = phone;
        this.email = email;
    }

    public long getId() {
        return id;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getPhone() {
        return phone;
    }

    public String getEmail() {
        return email;
    }
}

package fr._42.classes;

import java.util.StringJoiner;

public final class User {
    private String firstName;
    private String lastName;
    private Integer height;

    public User() {
        this("Default first name", "Default last name", 0);
    }

    public User(String firstName, String lastName, Integer height) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.height = height;
    }

    public int grow(int value) {
        if (height == null) {
            throw new IllegalStateException("Height has not been set");
        }
        height = Math.addExact(height, value);
        return height;
    }

    @Override
    public String toString() {
        return new StringJoiner(", ", "User[", "]")
                .add("firstName='" + firstName + "'")
                .add("lastName='" + lastName + "'")
                .add("height=" + height)
                .toString();
    }
}

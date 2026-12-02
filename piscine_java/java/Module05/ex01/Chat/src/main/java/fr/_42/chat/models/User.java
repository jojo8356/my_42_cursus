package fr._42.chat.models;

import java.util.ArrayList;
import java.util.List;
import java.util.Objects;

public class User {
    private Long id;
    private String login;
    private String password;
    private List<Chatroom> createdRooms = new ArrayList<>();
    private List<Chatroom> rooms = new ArrayList<>();

    public User() {
    }

    public User(Long id, String login, String password) {
        this.id = id;
        this.login = login;
        this.password = password;
    }

    public User(Long id, String login, String password,
                List<Chatroom> createdRooms, List<Chatroom> rooms) {
        this(id, login, password);
        setCreatedRooms(createdRooms);
        setRooms(rooms);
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

    public List<Chatroom> getCreatedRooms() {
        return createdRooms;
    }

    public void setCreatedRooms(List<Chatroom> createdRooms) {
        this.createdRooms = createdRooms == null
                ? new ArrayList<>() : new ArrayList<>(createdRooms);
    }

    public List<Chatroom> getRooms() {
        return rooms;
    }

    public void setRooms(List<Chatroom> rooms) {
        this.rooms = rooms == null ? new ArrayList<>() : new ArrayList<>(rooms);
    }

    public void addCreatedRoom(Chatroom room) {
        createdRooms.add(Objects.requireNonNull(room));
    }

    public void addRoom(Chatroom room) {
        rooms.add(Objects.requireNonNull(room));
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
        return id != null && user.id != null && id.equals(user.id);
    }

    @Override
    public int hashCode() {
        return id == null ? System.identityHashCode(this) : id.hashCode();
    }

    @Override
    public String toString() {
        return "User{id=" + id + ", login='" + login + "', createdRooms="
                + createdRooms.size() + ", rooms=" + rooms.size() + "}";
    }
}

package edu.school21.cinema.models;

import java.util.Date;

public final class LoginHistoryEntry {
    private final long id;
    private final long userId;
    private final Date authenticatedAt;
    private final String ipAddress;

    public LoginHistoryEntry(long id, long userId, Date authenticatedAt, String ipAddress) {
        this.id = id;
        this.userId = userId;
        this.authenticatedAt = new Date(authenticatedAt.getTime());
        this.ipAddress = ipAddress;
    }

    public long getId() {
        return id;
    }

    public long getUserId() {
        return userId;
    }

    public Date getAuthenticatedAt() {
        return new Date(authenticatedAt.getTime());
    }

    public String getIpAddress() {
        return ipAddress;
    }
}

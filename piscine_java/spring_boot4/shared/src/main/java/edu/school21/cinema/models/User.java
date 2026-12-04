package edu.school21.cinema.models;

import javax.persistence.Column;
import javax.persistence.Entity;
import javax.persistence.EnumType;
import javax.persistence.Enumerated;
import javax.persistence.GeneratedValue;
import javax.persistence.GenerationType;
import javax.persistence.Id;
import javax.persistence.PrePersist;
import javax.persistence.Table;
import javax.persistence.UniqueConstraint;
import java.time.LocalDateTime;

@Entity
@Table(name = "users", uniqueConstraints = {
        @UniqueConstraint(name = "uk_users_email", columnNames = "email"),
        @UniqueConstraint(name = "uk_users_confirmation_token", columnNames = "confirmation_token_hash")
})
public class User {
    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "first_name", nullable = false, length = 80)
    private String firstName;

    @Column(name = "last_name", nullable = false, length = 80)
    private String lastName;

    @Column(nullable = false, length = 254)
    private String email;

    @Column(nullable = false, length = 32)
    private String phone;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "user_role", nullable = false, length = 16)
    private UserRole role;

    @Enumerated(EnumType.STRING)
    @Column(name = "confirmation_status", nullable = false, length = 20)
    private AccountStatus confirmationStatus;

    @Column(name = "confirmation_token_hash", length = 64)
    private String confirmationTokenHash;

    @Column(name = "confirmation_expires_at")
    private LocalDateTime confirmationExpiresAt;

    @Column(name = "created_at", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "confirmed_at")
    private LocalDateTime confirmedAt;

    protected User() {
    }

    public User(String firstName, String lastName, String email, String phone, String passwordHash,
                UserRole role, AccountStatus confirmationStatus, String confirmationTokenHash,
                LocalDateTime confirmationExpiresAt) {
        this.firstName = firstName;
        this.lastName = lastName;
        this.email = email;
        this.phone = phone;
        this.passwordHash = passwordHash;
        this.role = role;
        this.confirmationStatus = confirmationStatus;
        this.confirmationTokenHash = confirmationTokenHash;
        this.confirmationExpiresAt = confirmationExpiresAt;
    }

    @PrePersist
    protected void beforeInsert() {
        if (createdAt == null) {
            createdAt = LocalDateTime.now();
        }
        if (confirmationStatus == AccountStatus.CONFIRMED && confirmedAt == null) {
            confirmedAt = createdAt;
        }
    }

    public boolean confirm(LocalDateTime now) {
        if (confirmationStatus != AccountStatus.NOT_CONFIRMED
                || confirmationTokenHash == null
                || confirmationExpiresAt == null
                || !confirmationExpiresAt.isAfter(now)) {
            return false;
        }
        confirmationStatus = AccountStatus.CONFIRMED;
        confirmationTokenHash = null;
        confirmationExpiresAt = null;
        confirmedAt = now;
        return true;
    }

    public void setConfirmationToken(String tokenHash, LocalDateTime expiresAt) {
        if (confirmationStatus == AccountStatus.CONFIRMED) {
            throw new IllegalStateException("A confirmed account cannot receive a confirmation token.");
        }
        confirmationTokenHash = tokenHash;
        confirmationExpiresAt = expiresAt;
    }

    public Long getId() {
        return id;
    }

    public String getFirstName() {
        return firstName;
    }

    public String getLastName() {
        return lastName;
    }

    public String getEmail() {
        return email;
    }

    public String getPhone() {
        return phone;
    }

    public String getPasswordHash() {
        return passwordHash;
    }

    public UserRole getRole() {
        return role;
    }

    public AccountStatus getConfirmationStatus() {
        return confirmationStatus;
    }

    public String getConfirmationTokenHash() {
        return confirmationTokenHash;
    }

    public LocalDateTime getConfirmationExpiresAt() {
        return confirmationExpiresAt;
    }

    public LocalDateTime getCreatedAt() {
        return createdAt;
    }

    public LocalDateTime getConfirmedAt() {
        return confirmedAt;
    }
}

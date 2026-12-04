package edu.school21.cinema.repositories;

import edu.school21.cinema.models.User;
import edu.school21.cinema.models.AccountStatus;
import edu.school21.cinema.models.UserRole;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDateTime;

import java.util.List;
import java.util.Optional;

public interface UserRepository extends JpaRepository<User, Long> {
    Optional<User> findByEmailIgnoreCase(String email);

    boolean existsByEmailIgnoreCase(String email);

    Optional<User> findByConfirmationTokenHash(String confirmationTokenHash);

    List<User> findAllByRoleOrderByIdAsc(UserRole role);

    @Modifying(clearAutomatically = true, flushAutomatically = true)
    @Query("update User u set u.confirmationStatus = :confirmedStatus, "
            + "u.confirmationTokenHash = null, u.confirmationExpiresAt = null, u.confirmedAt = :confirmedAt "
            + "where u.confirmationTokenHash = :tokenHash and u.confirmationStatus = :pendingStatus "
            + "and u.confirmationExpiresAt > :confirmedAt")
    int confirmPendingUser(@Param("tokenHash") String tokenHash,
                           @Param("pendingStatus") AccountStatus pendingStatus,
                           @Param("confirmedStatus") AccountStatus confirmedStatus,
                           @Param("confirmedAt") LocalDateTime confirmedAt);
}

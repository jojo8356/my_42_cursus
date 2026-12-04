package edu.school21.cinema.services;

import edu.school21.cinema.models.AccountStatus;
import edu.school21.cinema.repositories.UserRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.LocalDateTime;

@Service
public class ConfirmationService {
    private final UserRepository users;
    private final Clock clock;

    public ConfirmationService(UserRepository users, Clock clock) {
        this.users = users;
        this.clock = clock;
    }

    @Transactional
    public boolean confirm(String rawToken) {
        if (!ConfirmationTokens.isCanonicalUuid(rawToken)) {
            return false;
        }
        LocalDateTime confirmedAt = LocalDateTime.now(clock);
        int updated = users.confirmPendingUser(ConfirmationTokens.sha256(rawToken),
                AccountStatus.NOT_CONFIRMED, AccountStatus.CONFIRMED, confirmedAt);
        return updated == 1;
    }
}

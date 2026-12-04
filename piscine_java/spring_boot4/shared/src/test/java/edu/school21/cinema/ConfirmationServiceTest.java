package edu.school21.cinema;

import edu.school21.cinema.models.AccountStatus;
import edu.school21.cinema.repositories.UserRepository;
import edu.school21.cinema.services.ConfirmationService;
import edu.school21.cinema.services.ConfirmationTokens;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class ConfirmationServiceTest {
    private static final String RAW_TOKEN = "a6d2c398-95c4-45f0-908c-cf76d2970d35";
    private static final LocalDateTime NOW = LocalDateTime.of(2026, 1, 2, 3, 4, 5);

    private UserRepository users;
    private ConfirmationService service;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        Clock clock = Clock.fixed(Instant.parse("2026-01-02T03:04:05Z"), ZoneOffset.UTC);
        service = new ConfirmationService(users, clock);
    }

    @Test
    void performsOneAtomicUpdateForAValidUnexpiredToken() {
        when(users.confirmPendingUser(ConfirmationTokens.sha256(RAW_TOKEN),
                AccountStatus.NOT_CONFIRMED, AccountStatus.CONFIRMED, NOW)).thenReturn(1);

        assertTrue(service.confirm(RAW_TOKEN));

        verify(users).confirmPendingUser(ConfirmationTokens.sha256(RAW_TOKEN),
                AccountStatus.NOT_CONFIRMED, AccountStatus.CONFIRMED, NOW);
    }

    @Test
    void reportsAnExpiredUnknownOrAlreadyUsedTokenAsUnconfirmed() {
        when(users.confirmPendingUser(ConfirmationTokens.sha256(RAW_TOKEN),
                AccountStatus.NOT_CONFIRMED, AccountStatus.CONFIRMED, NOW)).thenReturn(0);

        assertFalse(service.confirm(RAW_TOKEN));
        verify(users).confirmPendingUser(ConfirmationTokens.sha256(RAW_TOKEN),
                AccountStatus.NOT_CONFIRMED, AccountStatus.CONFIRMED, NOW);
    }

    @Test
    void refusesMalformedTokensWithoutLookingUpOrUpdatingTheDatabase() {
        assertFalse(service.confirm("not-a-uuid"));
        assertFalse(service.confirm(null));
        verify(users, never()).confirmPendingUser(org.mockito.ArgumentMatchers.anyString(),
                org.mockito.ArgumentMatchers.any(AccountStatus.class),
                org.mockito.ArgumentMatchers.any(AccountStatus.class),
                org.mockito.ArgumentMatchers.any(LocalDateTime.class));
    }
}

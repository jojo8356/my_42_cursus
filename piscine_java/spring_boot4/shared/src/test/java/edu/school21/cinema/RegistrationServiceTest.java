package edu.school21.cinema;

import edu.school21.cinema.dto.RegistrationForm;
import edu.school21.cinema.exceptions.DuplicateEmailException;
import edu.school21.cinema.exceptions.EmailDeliveryException;
import edu.school21.cinema.exceptions.ValidationException;
import edu.school21.cinema.models.AccountStatus;
import edu.school21.cinema.models.User;
import edu.school21.cinema.models.UserRole;
import edu.school21.cinema.repositories.UserRepository;
import edu.school21.cinema.services.ConfirmationEmailSender;
import edu.school21.cinema.services.RegistrationService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Locale;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class RegistrationServiceTest {
    private UserRepository users;
    private PasswordEncoder passwordEncoder;
    private ConfirmationEmailSender emailSender;
    private Clock clock;

    @BeforeEach
    void setUp() {
        users = mock(UserRepository.class);
        passwordEncoder = mock(PasswordEncoder.class);
        emailSender = mock(ConfirmationEmailSender.class);
        clock = Clock.fixed(Instant.parse("2026-01-02T03:04:05Z"), ZoneOffset.UTC);
        when(passwordEncoder.encode("Cinema!2026")).thenReturn("$2a$12$hashed-value");
        when(users.saveAndFlush(any(User.class))).thenAnswer(invocation -> invocation.getArgument(0));
    }

    @Test
    void immediatelyConfirmsRegistrationForExercisesWithoutEmailConfirmation() {
        RegistrationService service = service(false);

        boolean confirmationRequired = service.register(validForm(), Locale.ENGLISH);

        assertFalse(confirmationRequired);
        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).saveAndFlush(saved.capture());
        assertEquals("ada@example.com", saved.getValue().getEmail());
        assertEquals(UserRole.USER, saved.getValue().getRole());
        assertEquals(AccountStatus.CONFIRMED, saved.getValue().getConfirmationStatus());
        assertEquals("$2a$12$hashed-value", saved.getValue().getPasswordHash());
        assertEquals(null, saved.getValue().getConfirmationTokenHash());
        verify(emailSender, never()).send(anyString(), anyString(), any(Locale.class));
    }

    @Test
    void normalizesEmailAndNamesBeforePersisting() {
        RegistrationForm form = validForm();
        form.setFirstName("  Ada ");
        form.setLastName(" Lovelace ");
        form.setEmail(" ADA@Example.COM ");

        service(false).register(form, Locale.ENGLISH);

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).saveAndFlush(saved.capture());
        assertEquals("Ada", saved.getValue().getFirstName());
        assertEquals("Lovelace", saved.getValue().getLastName());
        assertEquals("ada@example.com", saved.getValue().getEmail());
    }

    @Test
    void pendingRegistrationStoresOnlyAHashedSingleUseTokenAndSendsTheRawTokenOnce() {
        RegistrationService service = service(true);

        assertTrue(service.register(validForm(), Locale.FRENCH));

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(users).saveAndFlush(saved.capture());
        User user = saved.getValue();
        assertEquals(AccountStatus.NOT_CONFIRMED, user.getConfirmationStatus());
        assertNotNull(user.getConfirmationTokenHash());
        assertEquals(64, user.getConfirmationTokenHash().length());
        assertNotNull(user.getConfirmationExpiresAt());
        assertEquals("2026-01-03T03:04:05", user.getConfirmationExpiresAt().toString());
        ArgumentCaptor<String> token = ArgumentCaptor.forClass(String.class);
        verify(emailSender).send(anyString(), token.capture(), org.mockito.ArgumentMatchers.eq(Locale.FRENCH));
        assertNotEquals(token.getValue(), user.getConfirmationTokenHash());
        assertEquals(36, token.getValue().length());
    }

    @Test
    void rejectsDuplicateEmailWithoutPersistingOrSendingMail() {
        when(users.existsByEmailIgnoreCase("ada@example.com")).thenReturn(true);

        assertThrows(DuplicateEmailException.class,
                () -> service(true).register(validForm(), Locale.ENGLISH));

        verify(users, never()).saveAndFlush(any(User.class));
        verify(emailSender, never()).send(anyString(), anyString(), any(Locale.class));
    }

    @Test
    void refusesInvalidPasswordAndMismatchedConfirmationBeforeDatabaseAccess() {
        RegistrationForm form = validForm();
        form.setPassword("weak");
        form.setPasswordConfirmation("weak");
        assertThrows(ValidationException.class, () -> service(false).register(form, Locale.ENGLISH));
        verify(users, never()).existsByEmailIgnoreCase(anyString());

        RegistrationForm mismatch = validForm();
        mismatch.setPasswordConfirmation("Different1");
        assertThrows(ValidationException.class, () -> service(false).register(mismatch, Locale.ENGLISH));
    }

    @Test
    void wrapsMailDeliveryFailuresSoTheWebLayerCanReportThemSafely() {
        when(users.existsByEmailIgnoreCase("ada@example.com")).thenReturn(false);
        org.mockito.Mockito.doThrow(new IllegalStateException("smtp unavailable"))
                .when(emailSender).send(anyString(), anyString(), any(Locale.class));

        assertThrows(EmailDeliveryException.class,
                () -> service(true).register(validForm(), Locale.ENGLISH));
    }

    private RegistrationService service(boolean confirmationRequired) {
        return new RegistrationService(users, passwordEncoder, emailSender, clock, confirmationRequired, 86400L);
    }

    private static RegistrationForm validForm() {
        RegistrationForm form = new RegistrationForm();
        form.setFirstName("Ada");
        form.setLastName("Lovelace");
        form.setEmail("ada@example.com");
        form.setPhone("+7(777)777777");
        form.setPassword("Cinema!2026");
        form.setPasswordConfirmation("Cinema!2026");
        return form;
    }
}

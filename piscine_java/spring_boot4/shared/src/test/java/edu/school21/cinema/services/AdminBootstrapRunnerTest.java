package edu.school21.cinema.services;

import edu.school21.cinema.models.AccountStatus;
import edu.school21.cinema.models.User;
import edu.school21.cinema.models.UserRole;
import edu.school21.cinema.repositories.UserRepository;
import org.junit.jupiter.api.Test;
import org.springframework.boot.DefaultApplicationArguments;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

class AdminBootstrapRunnerTest {
    @Test
    void createsAnEncodedConfirmedAdministratorWhenConfigured() throws Exception {
        UserRepository users = mock(UserRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        when(users.findByEmailIgnoreCase("admin@example.com")).thenReturn(Optional.<User>empty());
        when(encoder.encode("StrongAdmin1")).thenReturn("bcrypt-hash");
        AdminBootstrapRunner runner = new AdminBootstrapRunner(users, encoder,
                " Admin@Example.com ", "StrongAdmin1");

        runner.run(new DefaultApplicationArguments(new String[0]));

        org.mockito.ArgumentCaptor<User> saved = org.mockito.ArgumentCaptor.forClass(User.class);
        verify(users).saveAndFlush(saved.capture());
        assertEquals("admin@example.com", saved.getValue().getEmail());
        assertEquals(UserRole.ADMIN, saved.getValue().getRole());
        assertEquals(AccountStatus.CONFIRMED, saved.getValue().getConfirmationStatus());
        assertEquals("bcrypt-hash", saved.getValue().getPasswordHash());
    }

    @Test
    void skipsProvisioningWhenNoInitialPasswordWasConfigured() throws Exception {
        UserRepository users = mock(UserRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        AdminBootstrapRunner runner = new AdminBootstrapRunner(users, encoder,
                "admin@example.com", " ");

        runner.run(new DefaultApplicationArguments(new String[0]));

        verifyNoInteractions(users, encoder);
    }

    @Test
    void refusesAWeakBootstrapPasswordBeforeDatabaseAccess() {
        UserRepository users = mock(UserRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        AdminBootstrapRunner runner = new AdminBootstrapRunner(users, encoder,
                "admin@example.com", "weak");

        assertThrows(IllegalStateException.class,
                () -> runner.run(new DefaultApplicationArguments(new String[0])));

        verifyNoInteractions(users, encoder);
    }

    @Test
    void refusesToSilentlyReuseAConfiguredEmailOwnedByANonAdministrator() {
        UserRepository users = mock(UserRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        User member = new User("Ada", "Lovelace", "admin@example.com", "+1(555)5551234",
                "hash", UserRole.USER, AccountStatus.CONFIRMED, null, null);
        when(users.findByEmailIgnoreCase("admin@example.com")).thenReturn(Optional.of(member));
        AdminBootstrapRunner runner = new AdminBootstrapRunner(users, encoder,
                "admin@example.com", "StrongAdmin1");

        assertThrows(IllegalStateException.class,
                () -> runner.run(new DefaultApplicationArguments(new String[0])));

        verify(users, never()).saveAndFlush(any(User.class));
        verifyNoInteractions(encoder);
    }

    @Test
    void leavesAnAlreadyConfirmedAdministratorUntouchedOnRestart() throws Exception {
        UserRepository users = mock(UserRepository.class);
        PasswordEncoder encoder = mock(PasswordEncoder.class);
        User administrator = new User("Cinema", "Administrator", "admin@example.com", "+1(000)0000000",
                "existing-hash", UserRole.ADMIN, AccountStatus.CONFIRMED, null, null);
        when(users.findByEmailIgnoreCase("admin@example.com")).thenReturn(Optional.of(administrator));
        AdminBootstrapRunner runner = new AdminBootstrapRunner(users, encoder,
                "admin@example.com", "StrongAdmin1");

        runner.run(new DefaultApplicationArguments(new String[0]));

        verify(users, never()).saveAndFlush(any(User.class));
        verifyNoInteractions(encoder);
    }
}

package fr._42.services;

import fr._42.exceptions.AlreadyAuthenticatedException;
import fr._42.exceptions.EntityNotFoundException;
import fr._42.models.User;
import fr._42.repositories.UsersRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class UsersServiceImplTest {
    @Mock
    private UsersRepository repository;
    private UsersServiceImpl service;

    @BeforeEach
    void setUp() {
        service = new UsersServiceImpl(repository);
    }

    @Test
    void correctCredentialsPersistTheAuthenticatedState() {
        User user = user(false);
        when(repository.findByLogin("alice")).thenReturn(user);

        assertTrue(service.authenticate("alice", "correct"));
        assertTrue(user.isAuthenticationSuccess());
        verify(repository).update(user);
    }

    @Test
    void incorrectPasswordDoesNotChangeOrPersistTheUser() {
        User user = user(false);
        when(repository.findByLogin("alice")).thenReturn(user);

        assertFalse(service.authenticate("alice", "wrong"));
        assertFalse(user.isAuthenticationSuccess());
        verify(repository, never()).update(user);
    }

    @Test
    void unknownLoginPropagatesNotFoundAndDoesNotUpdate() {
        when(repository.findByLogin("missing"))
                .thenThrow(new EntityNotFoundException("missing"));

        assertThrows(EntityNotFoundException.class,
                () -> service.authenticate("missing", "secret"));
        verify(repository, never()).update(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void alreadyAuthenticatedUserIsRejectedBeforeUpdate() {
        User user = user(true);
        when(repository.findByLogin("alice")).thenReturn(user);

        assertThrows(AlreadyAuthenticatedException.class,
                () -> service.authenticate("alice", "correct"));
        verify(repository, never()).update(org.mockito.ArgumentMatchers.any());
    }

    @Test
    void persistenceFailureRestoresInMemoryAuthenticationFlag() {
        User user = user(false);
        when(repository.findByLogin("alice")).thenReturn(user);
        org.mockito.Mockito.doThrow(new IllegalStateException("database down"))
                .when(repository).update(user);

        assertThrows(IllegalStateException.class,
                () -> service.authenticate("alice", "correct"));
        assertFalse(user.isAuthenticationSuccess());
        verify(repository).update(user);
    }

    @Test
    void blankLoginIsRejectedBeforeRepositoryAccess() {
        assertThrows(IllegalArgumentException.class,
                () -> service.authenticate("  ", "secret"));
        verifyNoInteractions(repository);
    }

    private static User user(boolean authenticated) {
        return new User(1L, "alice", "correct", authenticated);
    }
}

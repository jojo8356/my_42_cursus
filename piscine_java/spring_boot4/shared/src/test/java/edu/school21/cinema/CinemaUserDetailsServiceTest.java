package edu.school21.cinema;

import edu.school21.cinema.models.AccountStatus;
import edu.school21.cinema.models.User;
import edu.school21.cinema.models.UserRole;
import edu.school21.cinema.repositories.UserRepository;
import edu.school21.cinema.services.CinemaUserDetails;
import edu.school21.cinema.services.CinemaUserDetailsService;
import org.junit.jupiter.api.Test;
import org.springframework.security.core.userdetails.UsernameNotFoundException;

import java.util.Optional;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

class CinemaUserDetailsServiceTest {
    @Test
    void normalizesEmailAndMapsTheEnumRoleToTheSecurityAuthority() {
        UserRepository users = mock(UserRepository.class);
        User user = new User("Ada", "Lovelace", "ada@example.com", "+7(777)777777", "encoded",
                UserRole.ADMIN, AccountStatus.CONFIRMED, null, null);
        when(users.findByEmailIgnoreCase("ada@example.com")).thenReturn(Optional.of(user));
        CinemaUserDetailsService service = new CinemaUserDetailsService(users);

        CinemaUserDetails details = (CinemaUserDetails) service.loadUserByUsername(" ADA@Example.COM ");

        assertEquals("ada@example.com", details.getUsername());
        assertEquals("encoded", details.getPassword());
        assertEquals("ROLE_ADMIN", details.getAuthorities().iterator().next().getAuthority());
        assertTrue(details.isEnabled());
        assertTrue(details.isAdministrator());
        verify(users).findByEmailIgnoreCase("ada@example.com");
    }

    @Test
    void anUnconfirmedAccountIsNotEnabledForAuthentication() {
        User user = new User("Ada", "Lovelace", "ada@example.com", "+7(777)777777", "encoded",
                UserRole.USER, AccountStatus.NOT_CONFIRMED, "digest", java.time.LocalDateTime.now().plusDays(1));

        assertFalse(new CinemaUserDetails(user).isEnabled());
    }

    @Test
    void unknownEmailsUseSpringSecurityUsernameNotFoundContract() {
        UserRepository users = mock(UserRepository.class);
        when(users.findByEmailIgnoreCase("missing@example.com")).thenReturn(Optional.empty());

        assertThrows(UsernameNotFoundException.class,
                () -> new CinemaUserDetailsService(users).loadUserByUsername("missing@example.com"));
    }
}

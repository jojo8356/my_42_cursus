package edu.school21.cinema.interceptors;

import edu.school21.cinema.services.CsrfTokenService;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpSession;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CsrfTokenServiceTest {
    private final CsrfTokenService service = new CsrfTokenService();

    @Test
    void createsUnpredictableSessionBoundTokenAndReusesIt() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        String first = service.token(request);
        String second = service.token(request);
        assertNotNull(first);
        assertEquals(43, first.length());
        assertEquals(first, second);
        assertTrue(service.isValid(request, first));
    }

    @Test
    void rejectsMissingTamperedAndCrossSessionTokens() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        String token = service.token(request);
        assertFalse(service.isValid(request, null));
        assertFalse(service.isValid(request, token + "x"));

        MockHttpServletRequest other = new MockHttpServletRequest();
        service.token(other);
        assertFalse(service.isValid(other, token));
        assertNotEquals(request.getSession(false).getId(), other.getSession(false).getId());
    }

    @Test
    void doesNotCreateASessionWhenCheckingAnUnsafeRequestWithoutOne() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        assertFalse(service.isValid(request, "some-token"));
        assertNull(request.getSession(false));
    }

    @Test
    void tokenCanBeValidatedAfterSessionIsAttachedToAnotherRequest() {
        MockHttpServletRequest first = new MockHttpServletRequest();
        String token = service.token(first);
        MockHttpServletRequest next = new MockHttpServletRequest();
        next.setSession((MockHttpSession) first.getSession(false));
        assertTrue(service.isValid(next, token));
    }
}

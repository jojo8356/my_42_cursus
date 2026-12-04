package edu.school21.cinema.services;

import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;

import javax.servlet.http.Cookie;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

class BrowserIdentityServiceTest {
    private final BrowserIdentityService service = new BrowserIdentityService();

    @Test
    void generatesAUniqueHttpOnlySameSiteCookieForFirstVisit() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        MockHttpServletResponse response = new MockHttpServletResponse();
        String first = service.ensureIdentity(request, response);
        String second = service.ensureIdentity(new MockHttpServletRequest(), new MockHttpServletResponse());

        assertTrue(BrowserIdentityService.isCanonicalUuid(first));
        assertNotEquals(first, second);
        String header = response.getHeader("Set-Cookie");
        assertTrue(header.contains("HttpOnly"));
        assertTrue(header.contains("SameSite=Lax"));
        assertTrue(header.contains("Max-Age="));
        assertFalse(header.contains("Secure"));
    }

    @Test
    void honorsExistingValidCookieAndRotatesMalformedCookie() {
        String existing = UUID.randomUUID().toString();
        MockHttpServletRequest valid = new MockHttpServletRequest();
        valid.setCookies(new Cookie(BrowserIdentityService.COOKIE_NAME, existing));
        assertEquals(existing, service.ensureIdentity(valid, new MockHttpServletResponse()));

        MockHttpServletRequest malformed = new MockHttpServletRequest();
        malformed.setCookies(new Cookie(BrowserIdentityService.COOKIE_NAME, "../../attacker"));
        String replacement = service.ensureIdentity(malformed, new MockHttpServletResponse());
        assertTrue(BrowserIdentityService.isCanonicalUuid(replacement));
        assertNotEquals("../../attacker", replacement);
    }

    @Test
    void addsSecureAttributeOnlyForHttps() {
        MockHttpServletRequest request = new MockHttpServletRequest();
        request.setSecure(true);
        MockHttpServletResponse response = new MockHttpServletResponse();
        service.ensureIdentity(request, response);
        assertTrue(response.getHeader("Set-Cookie").contains("; Secure"));
    }
}

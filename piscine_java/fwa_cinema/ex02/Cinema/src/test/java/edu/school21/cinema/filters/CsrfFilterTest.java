package edu.school21.cinema.filters;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import edu.school21.cinema.security.CsrfTokens;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;

class CsrfFilterTest {
    private CsrfFilter filter;

    @BeforeEach
    void setUp() {
        filter = new CsrfFilter();
    }

    @Test
    void unsafeRequestWithoutSessionTokenIsForbidden() throws Exception {
        MockHttpServletRequest request = request("POST");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertEquals(403, response.getStatus());
        assertNull(chain.getRequest());
    }

    @Test
    void unsafeRequestRequiresExactSessionBoundToken() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String token = CsrfTokens.ensureToken(session);
        MockHttpServletRequest request = request("POST");
        request.setSession(session);
        request.addParameter("csrfToken", "wrong-token");
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(403, response.getStatus());
        assertNotNull(token);
    }

    @Test
    void unsafeRequestWithValidTokenContinues() throws Exception {
        MockHttpSession session = new MockHttpSession();
        String token = CsrfTokens.ensureToken(session);
        MockHttpServletRequest request = request("POST");
        request.setSession(session);
        request.addParameter("csrfToken", token);
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertEquals(200, response.getStatus());
        assertNotNull(chain.getRequest());
    }

    @Test
    void safeRequestsDoNotNeedCsrfState() throws Exception {
        MockHttpServletRequest request = request("GET");
        MockHttpServletResponse response = new MockHttpServletResponse();
        MockFilterChain chain = new MockFilterChain();

        filter.doFilter(request, response, chain);

        assertEquals(200, response.getStatus());
        assertNotNull(chain.getRequest());
    }

    private static MockHttpServletRequest request(String method) {
        MockHttpServletRequest request = new MockHttpServletRequest(method, "/signIn");
        request.setServletPath("/signIn");
        return request;
    }
}

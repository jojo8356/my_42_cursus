package edu.school21.cinema.filters;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;

import edu.school21.cinema.models.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.mock.web.MockHttpSession;

class AuthenticationFilterTest {
    private AuthenticationFilter filter;

    @BeforeEach
    void setUp() {
        filter = new AuthenticationFilter();
    }

    @Test
    void guestCanReachSignInAndSignUp() throws Exception {
        for (String path : new String[]{"/signIn", "/signUp"}) {
            MockHttpServletRequest request = request(path);
            MockHttpServletResponse response = new MockHttpServletResponse();
            MockFilterChain chain = new MockFilterChain();

            filter.doFilter(request, response, chain);

            assertEquals(200, response.getStatus());
            assertNotNull(chain.getRequest(), path);
        }
    }

    @Test
    void guestIsForbiddenFromProfileAndOtherProtectedRoutes() throws Exception {
        for (String path : new String[]{"/profile", "/images", "/images/asset.png"}) {
            MockHttpServletRequest request = request(path);
            MockHttpServletResponse response = new MockHttpServletResponse();
            MockFilterChain chain = new MockFilterChain();

            filter.doFilter(request, response, chain);

            assertEquals(403, response.getStatus(), path);
            assertNull(chain.getRequest(), path);
        }
    }

    @Test
    void signedInUserReachesProfileAndIsRedirectedFromGuestPages() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(User.SESSION_ATTRIBUTE,
                new User(1, "Ada", "Lovelace", "+33 6 00 00 00 42", "ada@example.com"));

        MockHttpServletRequest profileRequest = request("/profile");
        profileRequest.setSession(session);
        MockHttpServletResponse profileResponse = new MockHttpServletResponse();
        MockFilterChain profileChain = new MockFilterChain();
        filter.doFilter(profileRequest, profileResponse, profileChain);
        assertNotNull(profileChain.getRequest());
        assertEquals(200, profileResponse.getStatus());

        MockHttpServletRequest signInRequest = request("/signIn");
        signInRequest.setContextPath("/cinema");
        signInRequest.setSession(session);
        MockHttpServletResponse signInResponse = new MockHttpServletResponse();
        MockFilterChain signInChain = new MockFilterChain();
        filter.doFilter(signInRequest, signInResponse, signInChain);
        assertEquals("/cinema/profile", signInResponse.getRedirectedUrl());
        assertNull(signInChain.getRequest());
    }

    @Test
    void aSessionWithAnUnexpectedAttributeTypeIsNotAuthenticated() throws Exception {
        MockHttpSession session = new MockHttpSession();
        session.setAttribute(User.SESSION_ATTRIBUTE, "not-a-user");
        MockHttpServletRequest request = request("/profile");
        request.setSession(session);
        MockHttpServletResponse response = new MockHttpServletResponse();

        filter.doFilter(request, response, new MockFilterChain());

        assertEquals(403, response.getStatus());
    }

    private static MockHttpServletRequest request(String path) {
        MockHttpServletRequest request = new MockHttpServletRequest("GET", path);
        request.setServletPath(path);
        return request;
    }
}

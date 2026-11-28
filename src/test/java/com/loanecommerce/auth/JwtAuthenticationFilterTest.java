package com.loanecommerce.auth;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Clock;
import java.util.List;
import java.util.Set;
import java.util.stream.Collectors;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.mock.web.MockFilterChain;
import org.springframework.mock.web.MockHttpServletRequest;
import org.springframework.mock.web.MockHttpServletResponse;
import org.springframework.security.core.Authentication;
import org.springframework.security.core.GrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;

import com.loanecommerce.common.security.AuthPrincipal;
import com.loanecommerce.testsupport.TestProps;

class JwtAuthenticationFilterTest {

    private final JwtService jwt = new JwtService(TestProps.defaults(), Clock.systemUTC());
    private final JwtAuthenticationFilter filter = new JwtAuthenticationFilter(jwt);

    @AfterEach
    void clear() {
        SecurityContextHolder.clearContext();
    }

    private Authentication run(String authorizationHeader) throws Exception {
        MockHttpServletRequest req = new MockHttpServletRequest();
        if (authorizationHeader != null) {
            req.addHeader("Authorization", authorizationHeader);
        }
        MockFilterChain chain = new MockFilterChain();
        filter.doFilter(req, new MockHttpServletResponse(), chain);
        assertNotNull(chain.getRequest(), "chain must always continue");
        return SecurityContextHolder.getContext().getAuthentication();
    }

    @Test
    void validToken_authenticatesWithPermissionsAsAuthorities() throws Exception {
        String token = jwt.createAccessToken("user-9", List.of("ORDER_APPROVE", "ORDER_VIEW_ALL"));

        Authentication auth = run("Bearer " + token);

        assertEquals("user-9", ((AuthPrincipal) auth.getPrincipal()).userId());
        Set<String> authorities = auth.getAuthorities().stream()
                .map(GrantedAuthority::getAuthority).collect(Collectors.toSet());
        assertEquals(Set.of("ORDER_APPROVE", "ORDER_VIEW_ALL"), authorities);
    }

    @Test
    void invalidToken_leavesRequestUnauthenticated() throws Exception {
        assertNull(run("Bearer garbage"));
    }

    @Test
    void missingHeader_leavesRequestUnauthenticated() throws Exception {
        assertNull(run(null));
    }

    @Test
    void nonBearerScheme_isIgnored() throws Exception {
        assertNull(run("Basic dXNlcjpwYXNz"));
    }

    @Test
    void userWithNoPermissions_isAuthenticatedWithNoAuthorities() throws Exception {
        Authentication auth = run("Bearer " + jwt.createAccessToken("user-1", List.of()));

        assertTrue(auth.isAuthenticated());
        assertTrue(auth.getAuthorities().isEmpty());
    }
}

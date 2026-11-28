package com.loanecommerce.user;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.Arrays;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.authentication.AuthenticationCredentialsNotFoundException;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.junit.jupiter.SpringJUnitConfig;

/** Verifies that user-based permissions (authorities, no roles) drive @PreAuthorize("hasAuthority(...)"). */
@SpringJUnitConfig(PermissionEnforcementTest.Config.class)
class PermissionEnforcementTest {

    @Configuration
    @EnableMethodSecurity
    static class Config {
        @Bean
        Guarded guarded() {
            return new Guarded();
        }
    }

    public static class Guarded {
        @PreAuthorize("hasAuthority('ORDER_APPROVE')")
        public String approve() {
            return "approved";
        }

        @PreAuthorize("hasAuthority('PRODUCT_MANAGE')")
        public String manageProducts() {
            return "managed";
        }
    }

    @org.springframework.beans.factory.annotation.Autowired
    Guarded guarded;

    @Test
    @WithMockUser(authorities = "ORDER_APPROVE")
    void userWithThePermission_isAllowed() {
        assertEquals("approved", guarded.approve());
    }

    @Test
    @WithMockUser(authorities = { "PRODUCT_VIEW", "ORDER_CREATE" })
    void userWithoutThePermission_isDenied() {
        assertThrows(AccessDeniedException.class, () -> guarded.approve());
    }

    @Test
    @WithMockUser(authorities = "ORDER_APPROVE")
    void permissionsAreIndependent_oneDoesNotImplyAnother() {
        assertEquals("approved", guarded.approve());
        assertThrows(AccessDeniedException.class, () -> guarded.manageProducts());
    }

    @Test
    @WithMockUser(roles = "ADMIN")
    void rolesGrantNothing_onlyPermissionsCount() {
        assertThrows(AccessDeniedException.class, () -> guarded.approve());
    }

    @Test
    void anonymousCaller_isRejected() {
        assertThrows(AuthenticationCredentialsNotFoundException.class, () -> guarded.approve());
    }

    @Test
    void permissionCodes_matchTheSpecification() {
        List<String> expected = List.of("PRODUCT_VIEW", "PRODUCT_MANAGE", "CATEGORY_MANAGE", "BRANCH_MANAGE",
                "USER_MANAGE", "CUSTOMER_VIEW", "CUSTOMER_ADD", "ORDER_CREATE", "ORDER_VIEW_OWN", "ORDER_VIEW_ALL",
                "ORDER_APPROVE", "DASHBOARD_VIEW");

        assertEquals(expected, Arrays.stream(Permission.values()).map(Enum::name).toList());
    }
}

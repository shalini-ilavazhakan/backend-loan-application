package com.loanecommerce.user;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.EnumSet;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.loanecommerce.audit.AuditService;
import com.loanecommerce.common.config.AppProperties;
import com.loanecommerce.common.exception.BadRequestException;
import com.loanecommerce.testsupport.TestProps;

@ExtendWith(MockitoExtension.class)
class SuperAdminSeederTest {

    @Mock UserRepository repo;
    @Mock AuditService audit;

    private final Clock clock = Clock.fixed(Instant.parse("2026-11-28T06:00:00Z"), ZoneOffset.UTC);

    private SuperAdminSeeder seeder(AppProperties props) {
        return new SuperAdminSeeder(repo, props, clock, audit);
    }

    @Test
    void firstStartup_createsActiveSuperAdminWithEveryPermission() {
        when(repo.findByMobile("+919188285343")).thenReturn(Optional.empty());
        when(repo.save(any(User.class))).thenAnswer(i -> {
            User u = i.getArgument(0);
            u.setId("sa-1");
            return u;
        });

        seeder(TestProps.defaults()).run(null);

        ArgumentCaptor<User> saved = ArgumentCaptor.forClass(User.class);
        verify(repo).save(saved.capture());
        assertEquals("+919188285343", saved.getValue().getMobile());
        assertEquals("shalu8122000@gmail.com", saved.getValue().getEmail());
        assertEquals(UserStatus.ACTIVE, saved.getValue().getStatus());
        assertEquals(EnumSet.allOf(Permission.class), saved.getValue().getPermissions());
    }

    @Test
    void existingSuperAdminWithAllPermissions_isLeftAlone() {
        User u = new User();
        u.setStatus(UserStatus.ACTIVE);
        u.setPermissions(EnumSet.allOf(Permission.class));
        when(repo.findByMobile("+919188285343")).thenReturn(Optional.of(u));

        seeder(TestProps.defaults()).run(null);

        verify(repo, never()).save(any());
    }

    @Test
    void existingSuperAdminMissingPermissions_isRestored() {
        User u = new User();
        u.setStatus(UserStatus.BLOCKED);
        u.setPermissions(Set.of(Permission.PRODUCT_VIEW));
        when(repo.findByMobile("+919188285343")).thenReturn(Optional.of(u));

        seeder(TestProps.defaults()).run(null);

        verify(repo).save(u);
        assertEquals(UserStatus.ACTIVE, u.getStatus());
        assertEquals(EnumSet.allOf(Permission.class), u.getPermissions());
    }

    @Test
    void invalidConfiguredMobile_failsStartup() {
        AppProperties d = TestProps.defaults();
        AppProperties bad = new AppProperties(d.cors(), d.jwt(), d.otp(), d.sms(), d.email(), d.storage(),
                new AppProperties.SuperAdmin("Admin", "123", ""));

        assertThrows(BadRequestException.class, () -> seeder(bad).run(null));
    }
}

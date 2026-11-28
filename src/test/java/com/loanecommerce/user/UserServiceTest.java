package com.loanecommerce.user;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.ArgumentCaptor;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.mongodb.core.MongoTemplate;
import org.springframework.data.mongodb.core.query.Query;
import org.springframework.data.mongodb.core.query.UpdateDefinition;

import com.loanecommerce.audit.AuditService;
import com.loanecommerce.common.exception.BadRequestException;
import com.loanecommerce.common.exception.ConflictException;
import com.loanecommerce.common.exception.NotFoundException;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock UserRepository repo;
    @Mock MongoTemplate mongo;
    @Mock AuditService audit;
    @Mock ApplicationEventPublisher events;

    private final Clock clock = Clock.fixed(Instant.parse("2026-11-28T06:00:00Z"), ZoneOffset.UTC);
    private UserService service;

    @BeforeEach
    void setUp() {
        service = new UserService(repo, mongo, clock, audit, events);
    }

    private static User existing(String id, UserStatus status) {
        User u = new User();
        u.setId(id);
        u.setStatus(status);
        return u;
    }

    @Test
    void create_normalizesMobileAndEmail_andStoresPermissions() {
        when(repo.existsByMobile("+919876543210")).thenReturn(false);
        when(repo.existsByEmail("agent@example.com")).thenReturn(false);
        when(repo.save(any(User.class))).thenAnswer(i -> {
            User u = i.getArgument(0);
            u.setId("new-id");
            return u;
        });

        User created = service.create(new CreateUserCommand("  Asha  ", "98765 43210", "Agent@Example.com",
                Set.of(Permission.ORDER_CREATE, Permission.CUSTOMER_ADD), null, null), "admin-1");

        assertEquals("Asha", created.getName());
        assertEquals("+919876543210", created.getMobile());
        assertEquals("agent@example.com", created.getEmail());
        assertEquals(UserStatus.ACTIVE, created.getStatus());
        assertEquals(Set.of(Permission.ORDER_CREATE, Permission.CUSTOMER_ADD), created.getPermissions());
        verify(audit).log(eq("admin-1"), eq("USER_CREATED"), eq("user"), eq("new-id"), any(Map.class));
    }

    @Test
    void create_withBlankEmail_storesNoEmail() {
        when(repo.existsByMobile("+919876543210")).thenReturn(false);
        when(repo.save(any(User.class))).thenAnswer(i -> i.getArgument(0));

        User created = service.create(new CreateUserCommand("Asha", "9876543210", "  ", Set.of(), null, null), "a");

        assertEquals(null, created.getEmail());
        verify(repo, never()).existsByEmail(any());
    }

    @Test
    void create_duplicateMobile_is409() {
        when(repo.existsByMobile("+919876543210")).thenReturn(true);

        ConflictException ex = assertThrows(ConflictException.class, () -> service.create(
                new CreateUserCommand("Asha", "9876543210", null, Set.of(), null, null), "a"));

        assertEquals("DUPLICATE_MOBILE", ex.getCode());
        verify(repo, never()).save(any());
    }

    @Test
    void create_duplicateEmail_is409() {
        when(repo.existsByMobile("+919876543210")).thenReturn(false);
        when(repo.existsByEmail("a@b.com")).thenReturn(true);

        ConflictException ex = assertThrows(ConflictException.class, () -> service.create(
                new CreateUserCommand("Asha", "9876543210", "a@b.com", Set.of(), null, null), "a"));

        assertEquals("DUPLICATE_EMAIL", ex.getCode());
    }

    @Test
    void create_invalidMobile_is400() {
        assertThrows(BadRequestException.class, () -> service.create(
                new CreateUserCommand("Asha", "12345", null, Set.of(), null, null), "a"));
    }

    @Test
    void updatePermissions_writesSortedPermissionNames_andAudits() {
        when(repo.findById("u1")).thenReturn(Optional.of(existing("u1", UserStatus.ACTIVE)));

        service.updatePermissions("u1", Set.of(Permission.PRODUCT_VIEW, Permission.ORDER_CREATE), "admin-1");

        verify(mongo).updateFirst(any(Query.class), any(UpdateDefinition.class), eq(User.class));
        verify(audit).log(eq("admin-1"), eq("USER_PERMISSIONS_UPDATED"), eq("user"), eq("u1"),
                eq(Map.of("permissions", java.util.List.of("ORDER_CREATE", "PRODUCT_VIEW"))));
    }

    @Test
    void updatePermissions_onYourself_isRejected() {
        BadRequestException ex = assertThrows(BadRequestException.class,
                () -> service.updatePermissions("admin-1", Set.of(Permission.USER_MANAGE), "admin-1"));

        assertEquals("CANNOT_MODIFY_SELF", ex.getCode());
        verify(mongo, never()).updateFirst(any(Query.class), any(UpdateDefinition.class), eq(User.class));
    }

    @Test
    void updatePermissions_unknownUser_is404() {
        when(repo.findById("nope")).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.updatePermissions("nope", Set.of(), "admin-1"));
    }

    @Test
    void block_setsStatus_publishesEvent_andAudits() {
        when(repo.findById("u1")).thenReturn(Optional.of(existing("u1", UserStatus.ACTIVE)));

        service.block("u1", "admin-1");

        verify(mongo).updateFirst(any(Query.class), any(UpdateDefinition.class), eq(User.class));
        ArgumentCaptor<UserBlockedEvent> event = ArgumentCaptor.forClass(UserBlockedEvent.class);
        verify(events).publishEvent(event.capture());
        assertEquals("u1", event.getValue().userId());
        verify(audit).log(eq("admin-1"), eq("USER_BLOCKED"), eq("user"), eq("u1"), any(Map.class));
    }

    @Test
    void block_alreadyBlockedUser_isNoOp() {
        when(repo.findById("u1")).thenReturn(Optional.of(existing("u1", UserStatus.BLOCKED)));

        service.block("u1", "admin-1");

        verify(events, never()).publishEvent(any(Object.class));
        verify(audit, never()).log(any(), any(), any(), any(), any());
    }

    @Test
    void block_yourself_isRejected() {
        assertThrows(BadRequestException.class, () -> service.block("admin-1", "admin-1"));
    }

    @Test
    void unblock_reactivatesBlockedUser() {
        when(repo.findById("u1")).thenReturn(Optional.of(existing("u1", UserStatus.BLOCKED)));

        service.unblock("u1", "admin-1");

        verify(mongo).updateFirst(any(Query.class), any(UpdateDefinition.class), eq(User.class));
        verify(audit).log(eq("admin-1"), eq("USER_UNBLOCKED"), eq("user"), eq("u1"), any(Map.class));
    }

    @Test
    void findActiveByMobile_hidesBlockedUsers() {
        when(repo.findByMobile("+919876543210")).thenReturn(Optional.of(existing("u1", UserStatus.BLOCKED)));

        assertEquals(Optional.empty(), service.findActiveByMobile("+919876543210"));
    }
}

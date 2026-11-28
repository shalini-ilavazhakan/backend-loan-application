package com.loanecommerce.customer;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.dao.DuplicateKeyException;

import com.loanecommerce.audit.AuditService;
import com.loanecommerce.common.exception.BadRequestException;
import com.loanecommerce.common.exception.ConflictException;
import com.loanecommerce.common.exception.NotFoundException;
import com.loanecommerce.common.sequence.CounterService;

@ExtendWith(MockitoExtension.class)
class CustomerServiceTest {

    @Mock CustomerRepository repo;
    @Mock CounterService counters;
    @Mock AuditService audit;

    private final Clock clock = Clock.fixed(Instant.parse("2026-11-28T06:00:00Z"), ZoneOffset.UTC);
    private CustomerService service;

    @BeforeEach
    void setUp() {
        service = new CustomerService(repo, counters, audit, clock);
    }

    private static Customer existing() {
        return new Customer("1", "CUST-000007", "Ravi", "+919876543210", "agent", Instant.EPOCH);
    }

    @Test
    void create_normalizesMobile_andAssignsGeneratedId() {
        when(repo.findByMobile("+919876543210")).thenReturn(Optional.empty());
        when(counters.nextCustomerId()).thenReturn("CUST-000123");
        when(repo.save(any(Customer.class))).thenAnswer(i -> i.getArgument(0));

        Customer c = service.create("  Ravi Kumar ", "98765 43210", "agent-1");

        assertEquals("CUST-000123", c.customerId());
        assertEquals("Ravi Kumar", c.name());
        assertEquals("+919876543210", c.mobile());
        assertEquals("agent-1", c.createdBy());
    }

    @Test
    void create_duplicateMobile_is409_withClearMessageNamingTheExistingCustomer() {
        when(repo.findByMobile("+919876543210")).thenReturn(Optional.of(existing()));

        ConflictException ex = assertThrows(ConflictException.class,
                () -> service.create("Someone", "9876543210", "agent-1"));

        assertEquals("DUPLICATE_MOBILE", ex.getCode());
        assertTrue(ex.getMessage().contains("already exists"));
        assertTrue(ex.getMessage().contains("CUST-000007"));
        verify(repo, never()).save(any());
    }

    @Test
    void create_raceOnUniqueIndex_isAlsoReportedAs409() {
        when(repo.findByMobile("+919876543210")).thenReturn(Optional.empty(), Optional.of(existing()));
        when(counters.nextCustomerId()).thenReturn("CUST-000124");
        when(repo.save(any(Customer.class))).thenThrow(new DuplicateKeyException("dup"));

        ConflictException ex = assertThrows(ConflictException.class,
                () -> service.create("Ravi", "9876543210", "agent-1"));

        assertEquals("DUPLICATE_MOBILE", ex.getCode());
    }

    @Test
    void create_invalidMobile_is400() {
        assertThrows(BadRequestException.class, () -> service.create("Ravi", "12345", "agent-1"));
    }

    @Test
    void search_byMobile_normalizesInput() {
        when(repo.findByMobile("+919876543210")).thenReturn(Optional.of(existing()));

        assertEquals("CUST-000007", service.search("9876543210", null).customerId());
    }

    @Test
    void search_byCustomerId_isCaseInsensitive() {
        when(repo.findByCustomerId("CUST-000007")).thenReturn(Optional.of(existing()));

        assertEquals("Ravi", service.search(null, "cust-000007").name());
    }

    @Test
    void search_needsExactlyOneCriterion() {
        assertThrows(BadRequestException.class, () -> service.search(null, null));
        assertThrows(BadRequestException.class, () -> service.search("9876543210", "CUST-000007"));
        assertThrows(BadRequestException.class, () -> service.search(" ", ""));
    }

    @Test
    void search_notFound_is404() {
        when(repo.findByMobile("+919876543210")).thenReturn(Optional.empty());

        assertThrows(NotFoundException.class, () -> service.search("9876543210", null));
    }
}

package com.loanecommerce.order;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;

import com.loanecommerce.common.exception.BadRequestException;
import com.loanecommerce.common.exception.ConflictException;

class OrderStateTest {

    private static final Instant T0 = Instant.parse("2026-11-28T06:00:00Z");
    private static final Instant T1 = Instant.parse("2026-11-28T07:00:00Z");

    private static Order pending() {
        return Order.place("ORD-2026-000001", new CustomerSnapshot("CUST-000001", "Ravi", "+919876543210"),
                "agent-1",
                List.of(new OrderItem("p1", "TV-43", "TV", new BigDecimal("29999.50"), 2),
                        new OrderItem("p2", "FAN-1", "Fan", new BigDecimal("1500.00"), 3)),
                "note", T0);
    }

    @Test
    void newOrder_isPending_withTotalAndFirstHistoryEntry() {
        Order o = pending();

        assertEquals(OrderStatus.PENDING, o.status());
        assertEquals(new BigDecimal("64499.00"), o.totalAmount()); // 2*29999.50 + 3*1500.00
        assertEquals(1, o.statusHistory().size());
        assertEquals(new StatusChange(OrderStatus.PENDING, "agent-1", null, T0), o.statusHistory().get(0));
        assertNull(o.decidedBy());
        assertNull(o.decidedAt());
        assertEquals(T0, o.createdAt());
    }

    @Test
    void approve_movesPendingToApproved_andRecordsHistory() {
        Order o = pending().approve("admin-1", T1);

        assertEquals(OrderStatus.APPROVED, o.status());
        assertEquals("admin-1", o.decidedBy());
        assertEquals(T1, o.decidedAt());
        assertEquals(2, o.statusHistory().size());
        assertEquals(new StatusChange(OrderStatus.APPROVED, "admin-1", null, T1), o.statusHistory().get(1));
    }

    @Test
    void reject_movesPendingToRejected_withTrimmedReason() {
        Order o = pending().reject("admin-1", "  Documents incomplete ", T1);

        assertEquals(OrderStatus.REJECTED, o.status());
        assertEquals("Documents incomplete", o.statusHistory().get(1).reason());
        assertEquals("admin-1", o.decidedBy());
    }

    @Test
    void reject_requiresAReason() {
        assertThrows(BadRequestException.class, () -> pending().reject("admin-1", null, T1));
        assertThrows(BadRequestException.class, () -> pending().reject("admin-1", "   ", T1));
    }

    @Test
    void approvedOrder_cannotBeApprovedRejectedAgain() {
        Order approved = pending().approve("admin-1", T1);

        ConflictException a = assertThrows(ConflictException.class, () -> approved.approve("admin-2", T1));
        ConflictException r = assertThrows(ConflictException.class, () -> approved.reject("admin-2", "x", T1));

        assertEquals("ORDER_NOT_PENDING", a.getCode());
        assertEquals("ORDER_NOT_PENDING", r.getCode());
    }

    @Test
    void rejectedOrder_cannotBeApprovedOrRejectedAgain() {
        Order rejected = pending().reject("admin-1", "no", T1);

        assertThrows(ConflictException.class, () -> rejected.approve("admin-2", T1));
        assertThrows(ConflictException.class, () -> rejected.reject("admin-2", "again", T1));
    }

    @Test
    void decisionDoesNotChangeTheSnapshots() {
        Order before = pending();
        Order after = before.approve("admin-1", T1);

        assertEquals(before.items(), after.items());
        assertEquals(before.customer(), after.customer());
        assertEquals(before.totalAmount(), after.totalAmount());
        assertEquals(before.orderNo(), after.orderNo());
    }

    @Test
    void originalOrderIsNotMutated() {
        Order before = pending();
        before.approve("admin-1", T1);

        assertEquals(OrderStatus.PENDING, before.status());
        assertEquals(1, before.statusHistory().size());
    }
}

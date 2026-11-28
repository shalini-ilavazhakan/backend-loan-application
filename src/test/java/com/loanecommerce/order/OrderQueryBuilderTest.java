package com.loanecommerce.order;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.time.Instant;
import java.time.LocalDate;
import java.util.List;

import org.bson.Document;
import org.junit.jupiter.api.Test;
import org.springframework.data.mongodb.core.query.Query;

class OrderQueryBuilderTest {

    @SuppressWarnings("unchecked")
    private static List<Document> clauses(Query q) {
        return (List<Document>) q.getQueryObject().get("$and");
    }

    @Test
    void agentWithoutViewAll_isAlwaysRestrictedToOwnOrders_evenIfAnotherAgentIsRequested() {
        Query q = OrderQueryBuilder.build(false, "me", "someone-else", null, null, null);

        assertEquals("me", q.getQueryObject().get("agentId"));
        assertFalse(q.getQueryObject().toJson().contains("someone-else"));
    }

    @Test
    void viewAll_seesEveryOrder_whenNoFilter() {
        Query q = OrderQueryBuilder.build(true, "admin", null, null, null, null);

        assertTrue(q.getQueryObject().isEmpty());
    }

    @Test
    void viewAll_canFilterByAgent() {
        Query q = OrderQueryBuilder.build(true, "admin", "agent-7", null, null, null);

        assertEquals("agent-7", q.getQueryObject().get("agentId"));
    }

    @Test
    void statusFilter_isApplied() {
        Query q = OrderQueryBuilder.build(true, "admin", null, OrderStatus.PENDING, null, null);

        assertEquals(OrderStatus.PENDING, q.getQueryObject().get("status"));
    }

    @Test
    void dateRange_isInclusiveInIst() {
        Query q = OrderQueryBuilder.build(true, "admin", null, null,
                LocalDate.of(2026, 11, 1), LocalDate.of(2026, 11, 30));

        List<Document> and = clauses(q);
        // 2026-11-01 00:00 IST == 2026-10-31T18:30:00Z ; 2026-12-01 00:00 IST == 2026-11-30T18:30:00Z (exclusive)
        assertEquals(2, and.size());
        assertEquals(Instant.parse("2026-10-31T18:30:00Z"),
                toInstant(((Document) and.get(0).get("createdAt")).get("$gte")));
        assertEquals(Instant.parse("2026-11-30T18:30:00Z"),
                toInstant(((Document) and.get(1).get("createdAt")).get("$lt")));
    }

    private static Instant toInstant(Object value) {
        return value instanceof java.util.Date d ? d.toInstant() : (Instant) value;
    }
}

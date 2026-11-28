package com.loanecommerce.order;

import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;

import org.springframework.data.mongodb.core.query.Criteria;
import org.springframework.data.mongodb.core.query.Query;

/** Builds the order list query. Pure function so the ownership rule can be unit tested. */
final class OrderQueryBuilder {

    static final ZoneId IST = ZoneId.of("Asia/Kolkata");

    private OrderQueryBuilder() {
    }

    /**
     * @param viewAll true when the caller has ORDER_VIEW_ALL. When false the result is always restricted to
     *                {@code currentUserId}, and any requested agent filter is ignored.
     * @param from    inclusive, start of day IST
     * @param to      inclusive, end of day IST
     */
    static Query build(boolean viewAll, String currentUserId, String agentFilter, OrderStatus status,
            LocalDate from, LocalDate to) {
        List<Criteria> filters = new ArrayList<>();
        if (!viewAll) {
            filters.add(Criteria.where("agentId").is(currentUserId));
        } else if (agentFilter != null && !agentFilter.isBlank()) {
            filters.add(Criteria.where("agentId").is(agentFilter));
        }
        if (status != null) {
            filters.add(Criteria.where("status").is(status));
        }
        if (from != null) {
            filters.add(Criteria.where("createdAt").gte(from.atStartOfDay(IST).toInstant()));
        }
        if (to != null) {
            filters.add(Criteria.where("createdAt").lt(to.plusDays(1).atStartOfDay(IST).toInstant()));
        }
        if (filters.isEmpty()) {
            return new Query();
        }
        return filters.size() == 1 ? new Query(filters.get(0)) : new Query(new Criteria().andOperator(filters));
    }
}

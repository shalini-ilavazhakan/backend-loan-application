package com.loanecommerce.order;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;

import org.springframework.data.annotation.Id;
import org.springframework.data.annotation.Version;
import org.springframework.data.mongodb.core.mapping.Document;

import com.loanecommerce.common.exception.BadRequestException;
import com.loanecommerce.common.exception.ConflictException;

/**
 * An order placed by an agent for a customer. The state machine lives here so it can be unit tested without a
 * database: PENDING -> APPROVED or PENDING -> REJECTED, nothing else. {@code version} gives optimistic locking,
 * so two admins deciding the same order at once cannot both succeed.
 */
@Document("orders")
public record Order(
        @Id String id,
        String orderNo,
        CustomerSnapshot customer,
        String agentId,
        List<OrderItem> items,
        BigDecimal totalAmount,
        String notes,
        OrderStatus status,
        List<StatusChange> statusHistory,
        String decidedBy,
        Instant decidedAt,
        Instant createdAt,
        @Version Long version) {

    public static Order place(String orderNo, CustomerSnapshot customer, String agentId, List<OrderItem> items,
            String notes, Instant now) {
        BigDecimal total = items.stream().map(OrderItem::lineTotal).reduce(BigDecimal.ZERO, BigDecimal::add)
                .setScale(2, RoundingMode.HALF_UP);
        return new Order(null, orderNo, customer, agentId, List.copyOf(items), total, notes, OrderStatus.PENDING,
                List.of(new StatusChange(OrderStatus.PENDING, agentId, null, now)), null, null, now, null);
    }

    public Order approve(String by, Instant now) {
        return decide(OrderStatus.APPROVED, by, null, now);
    }

    public Order reject(String by, String reason, Instant now) {
        if (reason == null || reason.isBlank()) {
            throw new BadRequestException("REASON_REQUIRED", "A reason is required to reject an order");
        }
        return decide(OrderStatus.REJECTED, by, reason.trim(), now);
    }

    private Order decide(OrderStatus target, String by, String reason, Instant now) {
        if (status != OrderStatus.PENDING) {
            throw new ConflictException("ORDER_NOT_PENDING",
                    "Only PENDING orders can be approved or rejected. This order is " + status + ".");
        }
        List<StatusChange> history = new ArrayList<>(statusHistory);
        history.add(new StatusChange(target, by, reason, now));
        return new Order(id, orderNo, customer, agentId, items, totalAmount, notes, target, List.copyOf(history),
                by, now, createdAt, version);
    }
}

package com.loanecommerce.order.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.loanecommerce.order.CustomerSnapshot;
import com.loanecommerce.order.Order;
import com.loanecommerce.order.OrderItem;
import com.loanecommerce.order.OrderStatus;
import com.loanecommerce.order.StatusChange;

public record OrderResponse(
        String id,
        String orderNo,
        CustomerSnapshot customer,
        String agentId,
        String agentName,
        List<OrderItem> items,
        BigDecimal totalAmount,
        String notes,
        OrderStatus status,
        List<StatusChange> statusHistory,
        String decidedBy,
        Instant decidedAt,
        Instant createdAt) {

    public static OrderResponse from(Order o, String agentName) {
        return new OrderResponse(o.id(), o.orderNo(), o.customer(), o.agentId(), agentName, o.items(),
                o.totalAmount(), o.notes(), o.status(), o.statusHistory(), o.decidedBy(), o.decidedAt(),
                o.createdAt());
    }
}

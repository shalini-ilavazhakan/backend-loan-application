package com.loanecommerce.cart.dto;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

import com.loanecommerce.customer.dto.CustomerResponse;

/** The cart as shown to the agent, with live product details. Totals count only available items. */
public record CartView(
        CustomerResponse customer,
        List<Line> items,
        BigDecimal totalAmount,
        Instant updatedAt) {

    public record Line(
            String productId,
            String sku,
            String name,
            String image,
            BigDecimal price,
            int quantity,
            BigDecimal lineTotal,
            boolean available) {
    }
}

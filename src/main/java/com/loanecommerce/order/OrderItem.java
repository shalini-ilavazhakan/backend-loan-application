package com.loanecommerce.order;

import java.math.BigDecimal;

/** Product details copied into the order (price is display-only; no payment is taken). */
public record OrderItem(String productId, String sku, String name, BigDecimal price, int quantity) {

    public BigDecimal lineTotal() {
        return price.multiply(BigDecimal.valueOf(quantity));
    }
}

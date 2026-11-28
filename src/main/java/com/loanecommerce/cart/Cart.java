package com.loanecommerce.cart;

import java.time.Instant;
import java.util.List;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** One cart per agent (unique agentId). customerRef is the customer's business id, e.g. CUST-000123. */
@Document("carts")
public record Cart(
        @Id String id,
        String agentId,
        String customerRef,
        List<CartItem> items,
        Instant updatedAt) {

    public Cart withItems(List<CartItem> newItems, Instant now) {
        return new Cart(id, agentId, customerRef, List.copyOf(newItems), now);
    }

    public Cart withCustomer(String newCustomerRef, Instant now) {
        return new Cart(id, agentId, newCustomerRef, items, now);
    }
}

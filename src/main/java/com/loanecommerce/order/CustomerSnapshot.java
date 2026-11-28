package com.loanecommerce.order;

/** Customer details copied into the order, so later edits to the customer never change past orders. */
public record CustomerSnapshot(String customerId, String name, String mobile) {
}

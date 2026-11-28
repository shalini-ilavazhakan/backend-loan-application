package com.loanecommerce.order;

import java.time.Instant;

/** One entry of an order's statusHistory. {@code by} is the user id; {@code reason} is set for rejections. */
public record StatusChange(OrderStatus status, String by, String reason, Instant at) {
}

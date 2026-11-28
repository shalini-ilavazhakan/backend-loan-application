package com.loanecommerce.cart.dto;

import java.util.List;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

/** Replaces all items. customerId is optional: when omitted the cart keeps its current customer. */
public record ReplaceCartRequest(
        @NotNull @Size(max = 50, message = "A cart can hold at most 50 different products") List<@Valid @NotNull CartItemRequest> items,
        String customerId) {
}

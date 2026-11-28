package com.loanecommerce.cart.dto;

import jakarta.validation.constraints.NotBlank;

public record SetCustomerRequest(@NotBlank String customerId) {
}

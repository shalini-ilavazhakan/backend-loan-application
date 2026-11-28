package com.loanecommerce.order.dto;

import jakarta.validation.constraints.Size;

public record PlaceOrderRequest(@Size(max = 1000) String notes) {
}

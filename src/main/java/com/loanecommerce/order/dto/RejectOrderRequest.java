package com.loanecommerce.order.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RejectOrderRequest(@NotBlank(message = "A reason is required") @Size(max = 1000) String reason) {
}

package com.loanecommerce.auth.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record RefreshBody(@NotBlank @Size(max = 200) String refreshToken) {
}

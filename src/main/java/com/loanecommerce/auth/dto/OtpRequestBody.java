package com.loanecommerce.auth.dto;

import com.loanecommerce.auth.OtpChannel;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record OtpRequestBody(
        @NotBlank @Size(max = 254) String identifier,
        @NotNull OtpChannel channel) {
}

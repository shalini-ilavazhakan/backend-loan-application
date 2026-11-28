package com.loanecommerce.user.dto;

import java.util.Set;

import com.loanecommerce.user.Permission;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public record CreateUserRequest(
        @NotBlank @Size(max = 100) String name,
        @NotBlank String mobile,
        @Email @Size(max = 254) String email,
        @NotNull Set<@NotNull Permission> permissions) {
}

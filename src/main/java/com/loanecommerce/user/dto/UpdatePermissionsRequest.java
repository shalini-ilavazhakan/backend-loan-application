package com.loanecommerce.user.dto;

import java.util.Set;

import com.loanecommerce.user.Permission;

import jakarta.validation.constraints.NotNull;

public record UpdatePermissionsRequest(@NotNull Set<@NotNull Permission> permissions) {
}

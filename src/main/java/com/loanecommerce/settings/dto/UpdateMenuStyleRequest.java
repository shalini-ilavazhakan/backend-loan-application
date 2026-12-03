package com.loanecommerce.settings.dto;

import com.loanecommerce.settings.MenuStyle;

import jakarta.validation.constraints.NotNull;

public record UpdateMenuStyleRequest(@NotNull MenuStyle menuStyle) {
}

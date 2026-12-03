package com.loanecommerce.settings.dto;

import com.loanecommerce.settings.SiteTheme;

import jakarta.validation.constraints.NotNull;

public record UpdateThemeRequest(@NotNull SiteTheme theme) {
}

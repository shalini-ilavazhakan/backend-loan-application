package com.loanecommerce.settings.dto;

import java.time.Instant;

import com.loanecommerce.settings.MenuStyle;
import com.loanecommerce.settings.SiteSettings;
import com.loanecommerce.settings.SiteTheme;

/** Admin view of the site settings. */
public record SiteSettingsResponse(SiteTheme theme, MenuStyle menuStyle, String updatedBy, Instant updatedAt) {

    public static SiteSettingsResponse from(SiteSettings s) {
        return new SiteSettingsResponse(s.theme(), s.menuStyle(), s.updatedBy(), s.updatedAt());
    }
}

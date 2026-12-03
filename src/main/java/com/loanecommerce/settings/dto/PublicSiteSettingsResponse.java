package com.loanecommerce.settings.dto;

import com.loanecommerce.settings.SiteSettings;
import com.loanecommerce.settings.SiteTheme;

/** What every visitor's browser needs: just the theme (no audit fields). */
public record PublicSiteSettingsResponse(SiteTheme theme) {

    public static PublicSiteSettingsResponse from(SiteSettings s) {
        return new PublicSiteSettingsResponse(s.theme());
    }
}

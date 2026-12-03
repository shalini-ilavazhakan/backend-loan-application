package com.loanecommerce.settings.dto;

import com.loanecommerce.settings.MenuStyle;
import com.loanecommerce.settings.SiteSettings;
import com.loanecommerce.settings.SiteTheme;

/** What every visitor's browser needs: the look only (no audit fields). */
public record PublicSiteSettingsResponse(SiteTheme theme, MenuStyle menuStyle) {

    public static PublicSiteSettingsResponse from(SiteSettings s) {
        return new PublicSiteSettingsResponse(s.theme(), s.menuStyle());
    }
}

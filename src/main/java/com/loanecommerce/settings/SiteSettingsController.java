package com.loanecommerce.settings;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import com.loanecommerce.common.security.SecurityUtils;
import com.loanecommerce.settings.dto.PublicSiteSettingsResponse;
import com.loanecommerce.settings.dto.SiteSettingsResponse;
import com.loanecommerce.settings.dto.UpdateMenuStyleRequest;
import com.loanecommerce.settings.dto.UpdateThemeRequest;

import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/**
 * Site settings. Reading the theme is public (every visitor's browser needs it); changing it needs USER_MANAGE,
 * the super-admin permission.
 */
@RestController
@Tag(name = "Site settings")
public class SiteSettingsController {

    private final SiteSettingsService settings;

    public SiteSettingsController(SiteSettingsService settings) {
        this.settings = settings;
    }

    @GetMapping("/api/public/settings")
    public PublicSiteSettingsResponse publicSettings() {
        return PublicSiteSettingsResponse.from(settings.get());
    }

    @GetMapping("/api/admin/settings")
    @PreAuthorize("hasAuthority('USER_MANAGE')")
    public SiteSettingsResponse get() {
        return SiteSettingsResponse.from(settings.get());
    }

    @PutMapping("/api/admin/settings/theme")
    @PreAuthorize("hasAuthority('USER_MANAGE')")
    public SiteSettingsResponse updateTheme(@Valid @RequestBody UpdateThemeRequest req) {
        return SiteSettingsResponse.from(settings.updateTheme(req.theme(), SecurityUtils.currentUserId()));
    }

    @PutMapping("/api/admin/settings/menu-style")
    @PreAuthorize("hasAuthority('USER_MANAGE')")
    public SiteSettingsResponse updateMenuStyle(@Valid @RequestBody UpdateMenuStyleRequest req) {
        return SiteSettingsResponse.from(settings.updateMenuStyle(req.menuStyle(), SecurityUtils.currentUserId()));
    }
}

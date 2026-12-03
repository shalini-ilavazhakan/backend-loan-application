package com.loanecommerce.settings;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** The single site-wide settings document (id {@value #ID}). */
@Document("site_settings")
public record SiteSettings(
        @Id String id,
        SiteTheme theme,
        String updatedBy,
        Instant updatedAt) {

    public static final String ID = "site";

    public static SiteSettings defaults() {
        return new SiteSettings(ID, SiteTheme.TRUST_BLUE, null, null);
    }
}

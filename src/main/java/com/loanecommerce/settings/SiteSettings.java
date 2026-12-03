package com.loanecommerce.settings;

import java.time.Instant;

import org.springframework.data.annotation.Id;
import org.springframework.data.mongodb.core.mapping.Document;

/** The single site-wide settings document (id {@value #ID}). */
@Document("site_settings")
public record SiteSettings(
        @Id String id,
        SiteTheme theme,
        MenuStyle menuStyle,
        String updatedBy,
        Instant updatedAt) {

    public static final String ID = "site";

    public static SiteSettings defaults() {
        return new SiteSettings(ID, SiteTheme.TRUST_BLUE, MenuStyle.PLAIN, null, null);
    }

    /** Fills values missing from documents saved before a field existed. */
    SiteSettings withDefaults() {
        return new SiteSettings(ID,
                theme == null ? SiteTheme.TRUST_BLUE : theme,
                menuStyle == null ? MenuStyle.PLAIN : menuStyle,
                updatedBy, updatedAt);
    }
}

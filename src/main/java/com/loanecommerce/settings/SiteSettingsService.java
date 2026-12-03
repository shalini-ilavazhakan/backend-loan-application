package com.loanecommerce.settings;

import java.time.Clock;
import java.time.Instant;
import java.util.Map;

import org.springframework.stereotype.Service;

import com.loanecommerce.audit.AuditService;
import com.loanecommerce.common.exception.BadRequestException;

@Service
public class SiteSettingsService {

    private final SiteSettingsRepository repo;
    private final AuditService audit;
    private final Clock clock;

    public SiteSettingsService(SiteSettingsRepository repo, AuditService audit, Clock clock) {
        this.repo = repo;
        this.audit = audit;
        this.clock = clock;
    }

    /** Current settings; defaults (Trust blue) until a super admin saves a choice. */
    public SiteSettings get() {
        return repo.findById(SiteSettings.ID).orElseGet(SiteSettings::defaults);
    }

    public SiteSettings updateTheme(SiteTheme theme, String actorId) {
        if (theme == null) {
            throw new BadRequestException("A theme is required");
        }
        SiteTheme previous = get().theme();
        SiteSettings saved = repo.save(new SiteSettings(SiteSettings.ID, theme, actorId, Instant.now(clock)));
        audit.log(actorId, "SITE_THEME_CHANGED", "site_settings", SiteSettings.ID,
                Map.of("from", previous.name(), "to", theme.name()));
        return saved;
    }
}

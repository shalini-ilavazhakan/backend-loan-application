package com.loanecommerce.settings;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Map;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.loanecommerce.audit.AuditService;
import com.loanecommerce.common.exception.BadRequestException;

@ExtendWith(MockitoExtension.class)
class SiteSettingsServiceTest {

    private static final Instant NOW = Instant.parse("2026-12-03T10:00:00Z");

    @Mock SiteSettingsRepository repo;
    @Mock AuditService audit;

    private SiteSettingsService service;

    @BeforeEach
    void setUp() {
        service = new SiteSettingsService(repo, audit, Clock.fixed(NOW, ZoneOffset.UTC));
    }

    @Test
    void get_defaultsToTrustBlue_whenNothingSaved() {
        when(repo.findById(SiteSettings.ID)).thenReturn(Optional.empty());

        SiteSettings s = service.get();

        assertEquals(SiteTheme.TRUST_BLUE, s.theme());
        assertEquals(MenuStyle.PLAIN, s.menuStyle());
        assertNull(s.updatedBy());
    }

    @Test
    void updateTheme_savesSingletonAndAuditsChange() {
        when(repo.findById(SiteSettings.ID)).thenReturn(Optional.empty());
        when(repo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        SiteSettings saved = service.updateTheme(SiteTheme.FRESH_GREEN, "admin-1");

        assertEquals(new SiteSettings("site", SiteTheme.FRESH_GREEN, MenuStyle.PLAIN, "admin-1", NOW), saved);
        verify(audit).log(eq("admin-1"), eq("SITE_THEME_CHANGED"), eq("site_settings"), eq("site"),
                eq(Map.of("from", "TRUST_BLUE", "to", "FRESH_GREEN")));
    }

    @Test
    void updateTheme_rejectsNull() {
        assertThrows(BadRequestException.class, () -> service.updateTheme(null, "admin-1"));
        verify(repo, never()).save(any());
    }

    @Test
    void updateMenuStyle_keepsThemeAndAudits() {
        when(repo.findById(SiteSettings.ID)).thenReturn(Optional.of(
                new SiteSettings("site", SiteTheme.SUNRISE, MenuStyle.PLAIN, "admin-0", NOW)));
        when(repo.save(any())).thenAnswer(inv -> inv.getArgument(0));

        SiteSettings saved = service.updateMenuStyle(MenuStyle.BOLD, "admin-1");

        assertEquals(new SiteSettings("site", SiteTheme.SUNRISE, MenuStyle.BOLD, "admin-1", NOW), saved);
        verify(audit).log(eq("admin-1"), eq("SITE_MENU_STYLE_CHANGED"), eq("site_settings"), eq("site"),
                eq(Map.of("from", "PLAIN", "to", "BOLD")));
    }

    @Test
    void get_fillsMenuStyleForOlderDocuments() {
        when(repo.findById(SiteSettings.ID)).thenReturn(Optional.of(
                new SiteSettings("site", SiteTheme.FRESH_GREEN, null, "admin-0", NOW)));

        assertEquals(MenuStyle.PLAIN, service.get().menuStyle());
        assertEquals(SiteTheme.FRESH_GREEN, service.get().theme());
    }

    @Test
    void updateMenuStyle_rejectsNull() {
        assertThrows(BadRequestException.class, () -> service.updateMenuStyle(null, "admin-1"));
        verify(repo, never()).save(any());
    }
}

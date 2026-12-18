package com.campusslot.service;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;

import com.campusslot.AppContext;
import com.campusslot.TestSupport;
import com.campusslot.database.DatabaseManager;
import com.campusslot.model.Theme;
import com.campusslot.repository.jdbc.JdbcSettingsRepository;
import java.nio.file.Path;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class SettingsServiceTest {

    private AppContext app;

    @BeforeEach
    void setUp() {
        app = TestSupport.inMemoryApp(TestSupport.clock());
    }

    @AfterEach
    void tearDown() {
        app.close();
    }

    @Test
    void theDefaultThemeIsLight() {
        assertEquals(Theme.LIGHT, app.settingsService().theme());
    }

    @Test
    void aChosenThemeIsRememberedAndCanBeChangedBack() {
        app.settingsService().setTheme(Theme.DARK);
        assertEquals(Theme.DARK, app.settingsService().theme());
        app.settingsService().setTheme(Theme.LIGHT);
        assertEquals(Theme.LIGHT, app.settingsService().theme());
    }

    @Test
    void anUnrecognisedStoredValueFallsBackToLight() {
        new JdbcSettingsRepository(app.database()).put("theme", "NEON");
        assertEquals(Theme.LIGHT, app.settingsService().theme());
    }

    @Test
    void aNullThemeIsRejected() {
        assertThrows(NullPointerException.class, () -> app.settingsService().setTheme(null));
    }

    @Test
    void theThemeSurvivesLoadingDemonstrationData() {
        app.settingsService().setTheme(Theme.DARK);
        app.demoDataService().load();
        assertEquals(Theme.DARK, app.settingsService().theme());
    }

    @Test
    void theThemeSurvivesAnApplicationRestart(@TempDir Path folder) {
        Path file = folder.resolve("campusslot.db");
        try (AppContext first = new AppContext(DatabaseManager.forFile(file), TestSupport.clock())) {
            first.settingsService().setTheme(Theme.DARK);
        }
        try (AppContext second = new AppContext(DatabaseManager.forFile(file), TestSupport.clock())) {
            assertEquals(Theme.DARK, second.settingsService().theme());
        }
    }
}

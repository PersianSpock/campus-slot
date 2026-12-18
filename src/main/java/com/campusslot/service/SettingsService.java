package com.campusslot.service;

import com.campusslot.model.Theme;
import com.campusslot.repository.SettingsRepository;
import java.util.Objects;

/** Reads and saves the operator's application preferences. */
public class SettingsService {

    private static final String THEME_KEY = "theme";

    private final SettingsRepository settings;

    public SettingsService(SettingsRepository settings) {
        this.settings = settings;
    }

    /** The saved theme, or {@link Theme#LIGHT} if none has been chosen. */
    public Theme theme() {
        return Theme.fromStored(settings.find(THEME_KEY).orElse(null));
    }

    public void setTheme(Theme theme) {
        settings.put(THEME_KEY, Objects.requireNonNull(theme, "theme").name());
    }
}

package com.campusslot.controller;

import com.campusslot.AppContext;
import com.campusslot.model.Theme;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.util.List;
import java.util.Objects;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;
import javafx.scene.Scene;

/** Loads FXML screens and gives each controller the application context. */
public final class Views {

    private static Theme currentTheme = Theme.LIGHT;

    private Views() {
    }

    /** Loads {@code views/<name>.fxml}; its controller must have an {@code AppContext} constructor. */
    public static Parent load(String name, AppContext app) {
        URL resource = Objects.requireNonNull(
                Views.class.getResource("/views/" + name + ".fxml"), "Missing view " + name);
        FXMLLoader loader = new FXMLLoader(resource);
        loader.setControllerFactory(type -> {
            try {
                return type.getDeclaredConstructor(AppContext.class).newInstance(app);
            } catch (ReflectiveOperationException e) {
                throw new IllegalStateException("Cannot create controller " + type.getName(), e);
            }
        });
        try {
            return loader.load();
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot load view " + name, e);
        }
    }

    /**
     * Chooses the theme for every window opened or refreshed from now on. This is
     * deliberately global: a theme applies to the whole application, including dialogs,
     * which are separate windows that do not inherit their owner's stylesheets.
     */
    public static void useTheme(Theme theme) {
        currentTheme = Objects.requireNonNull(theme, "theme");
    }

    /** The stylesheets for the current theme: the base styles, plus the dark overrides if needed. */
    public static List<String> stylesheets() {
        String base = resource("/styles/app.css");
        return currentTheme == Theme.DARK ? List.of(base, resource("/styles/dark.css")) : List.of(base);
    }

    /** Switches an open window to the current theme. */
    public static void apply(Scene scene) {
        scene.getStylesheets().setAll(stylesheets());
    }

    private static String resource(String path) {
        return Objects.requireNonNull(Views.class.getResource(path), "Missing " + path).toExternalForm();
    }
}

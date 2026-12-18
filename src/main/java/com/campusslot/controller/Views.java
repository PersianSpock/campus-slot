package com.campusslot.controller;

import com.campusslot.AppContext;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.net.URL;
import java.util.Objects;
import javafx.fxml.FXMLLoader;
import javafx.scene.Parent;

/** Loads FXML screens and gives each controller the application context. */
public final class Views {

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

    public static String stylesheet() {
        return Objects.requireNonNull(Views.class.getResource("/styles/app.css")).toExternalForm();
    }
}

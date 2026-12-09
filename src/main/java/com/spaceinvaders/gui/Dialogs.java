package com.spaceinvaders.gui;

import java.awt.Component;

/** Servicio de diálogos; la implementación por defecto usa {@link ArcadeDialogs} y las pruebas pueden sustituirla. */
public interface Dialogs {
    void error(Component parent, String title, String message);
    boolean confirm(Component parent, String title, String message);

    /** Implementación real: diálogos modales con la identidad visual del juego. */
    Dialogs ARCADE = new Dialogs() {
        @Override public void error(Component parent, String title, String message) { ArcadeDialogs.error(parent, title, message); }
        @Override public boolean confirm(Component parent, String title, String message) { return ArcadeDialogs.confirm(parent, title, message); }
    };
}

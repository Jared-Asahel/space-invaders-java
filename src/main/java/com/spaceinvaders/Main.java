package com.spaceinvaders;

import com.spaceinvaders.gui.MainFrame;
import com.spaceinvaders.gui.Theme;
import com.spaceinvaders.managers.AppContext;

import javax.swing.*;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Punto de entrada de SPACE INVADERS CU2.
 * Prepara el aspecto visual, la carga de datos persistentes y recursos, y abre la ventana principal.
 */
public final class Main {
    private static final Logger LOG = Logger.getLogger(Main.class.getName());
    private Main() { }

    public static void main(String[] args) {
        System.setProperty("apple.laf.useScreenMenuBar", "false");       // menú dentro de la ventana (aspecto arcade)
        System.setProperty("sun.java2d.opengl", "false");
        // Ningún error no capturado debe cerrar el juego en silencio: se registra y se informa al usuario
        Thread.setDefaultUncaughtExceptionHandler((t, ex) -> {
            LOG.log(Level.SEVERE, "Error no controlado en " + t.getName(), ex);
            SwingUtilities.invokeLater(() -> JOptionPane.showMessageDialog(null,
                    "Ocurrió un error inesperado:\n" + ex, "SPACE INVADERS CU2", JOptionPane.ERROR_MESSAGE));
        });
        SwingUtilities.invokeLater(Main::launch);
    }

    private static void launch() {
        try {
            Theme.installLookAndFeel();
            AppContext ctx = AppContext.create();
            Theme.init(ctx.resources());
            Theme.installLookAndFeel();                                   // reaplica con la fuente del juego ya cargada
            new MainFrame(ctx).setVisible(true);
        } catch (RuntimeException e) {
            LOG.log(Level.SEVERE, "No se pudo iniciar el juego", e);
            JOptionPane.showMessageDialog(null, "No se pudo iniciar el juego:\n" + e.getMessage(), "Error", JOptionPane.ERROR_MESSAGE);
            System.exit(1);
        }
    }
}

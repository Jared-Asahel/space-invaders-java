package com.spaceinvaders.gui;

import com.spaceinvaders.config.GameConfig;
import com.spaceinvaders.managers.AppContext;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

/**
 * Ventana principal (JFrame): marco, icono, barra de menús (JMenuBar) y eventos de ventana.
 * La navegación entre pantallas la realiza {@link ScreenRouter}.
 */
public class MainFrame extends JFrame {
    private final AppContext ctx;
    private final ScreenRouter router;
    private final JMenuItem pauseItem = new JMenuItem("Pausar partida");
    private final JMenuBar menuBar;
    private boolean fullscreen;
    private boolean switching;          // true mientras se cambia de modo: evita la pausa automática por pérdida de foco
    private Rectangle windowedBounds;

    @SuppressWarnings("this-escape")
    public MainFrame(AppContext ctx) {
        super(GameConfig.TITLE);
        this.ctx = ctx;
        this.router = new ScreenRouter(ctx, this::closeWindow);
        router.setScreenListener(this::onScreenChanged);
        setContentPane(router.getRoot());
        menuBar = buildMenuBar();
        setJMenuBar(menuBar);
        installFullscreenKeys();
        installIcon();
        setDefaultCloseOperation(DO_NOTHING_ON_CLOSE);
        addWindowListener(new WindowAdapter() {
            @Override public void windowClosing(WindowEvent e) { router.exit(); }
            @Override public void windowDeactivated(WindowEvent e) { if (!switching) router.pauseGame(); }   // pausa automática al perder el foco
        });
        setResizable(false);
        pack();
        setLocationRelativeTo(null);
        installQuitHandler();
        router.start();
    }

    public boolean isFullscreen() { return fullscreen; }

    /** F11 y Alt+Enter alternan pantalla completa; se registran en el panel raíz para que funcionen con el menú oculto. */
    private void installFullscreenKeys() {
        InputMap im = getRootPane().getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW);
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_F11, 0), "fullscreen");
        im.put(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, InputEvent.ALT_DOWN_MASK), "fullscreen");
        getRootPane().getActionMap().put("fullscreen", new AbstractAction() {
            @Override public void actionPerformed(ActionEvent e) { toggleFullscreen(); }
        });
    }

    /**
     * Alterna entre ventana normal y pantalla completa sin bordes (ocupa todo el monitor actual). No se usa el modo
     * exclusivo para que los diálogos, el foco y el cambio de aplicación funcionen igual en Windows y macOS.
     * La partida continúa: la ventana se vuelve a mostrar sin pausar y el panel de juego recupera el foco.
     */
    public void toggleFullscreen() {
        switching = true;
        boolean toFull = !fullscreen;
        GraphicsConfiguration gc = getGraphicsConfiguration();
        if (gc == null) gc = GraphicsEnvironment.getLocalGraphicsEnvironment().getDefaultScreenDevice().getDefaultConfiguration();
        Rectangle screen = gc.getBounds();
        if (toFull) windowedBounds = getBounds();
        dispose();                                  // setUndecorated sólo se permite con la ventana no visible
        setUndecorated(toFull);
        menuBar.setVisible(!toFull);
        if (toFull) {
            setBounds(screen);
        } else {
            pack();
            if (windowedBounds != null) setLocation(windowedBounds.x, windowedBounds.y); else setLocationRelativeTo(null);
        }
        fullscreen = toFull;
        setVisible(true);
        toFront();
        requestFocus();
        router.refocus();
        javax.swing.Timer release = new Timer(900, e -> { switching = false; router.refocus(); });
        release.setRepeats(false);
        release.start();
    }

    private void closeWindow() {
        dispose();
        System.exit(0);
    }

    private void onScreenChanged(Navigator.Screen s) {
        pauseItem.setEnabled(s == Navigator.Screen.GAME || s == Navigator.Screen.PAUSE);
        pauseItem.setText(s == Navigator.Screen.PAUSE ? "Reanudar partida" : "Pausar partida");
    }

    // ------------------------------------------------------------ barra de menús
    private JMenuBar buildMenuBar() {
        int mask = Toolkit.getDefaultToolkit().getMenuShortcutKeyMaskEx();
        JMenuBar bar = new JMenuBar();
        bar.setBackground(Theme.PANEL);
        JMenu game = menu("Juego");
        game.add(item("Nueva partida", KeyStroke.getKeyStroke(KeyEvent.VK_N, mask), router::showModeSelect));
        pauseItem.addActionListener(e -> {
            if (router.getCurrentScreen() == Navigator.Screen.GAME) router.pauseGame();
            else if (router.getCurrentScreen() == Navigator.Screen.PAUSE) router.resumeGame();
        });
        pauseItem.setAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_P, mask));
        pauseItem.setFont(Theme.font(12f));
        pauseItem.setEnabled(false);
        game.add(pauseItem);
        game.add(item("Menú principal", KeyStroke.getKeyStroke(KeyEvent.VK_M, mask), router::showMenu));
        game.addSeparator();
        game.add(item("Salir", KeyStroke.getKeyStroke(KeyEvent.VK_Q, mask), router::exit));
        JMenu view = menu("Ver");
        view.add(item("Instrucciones", KeyStroke.getKeyStroke(KeyEvent.VK_F1, 0), router::showInstructions));
        view.add(item("Récords", KeyStroke.getKeyStroke(KeyEvent.VK_F2, 0), router::showScores));
        view.add(item("Opciones", KeyStroke.getKeyStroke(KeyEvent.VK_F3, 0),
                () -> router.showOptions(router.getCurrentScreen() == Navigator.Screen.PAUSE ? Navigator.Screen.PAUSE : Navigator.Screen.MENU)));
        view.addSeparator();
        // F11 se gestiona en el RootPane (junto con Alt+Enter), incluso cuando la barra se oculta.
        // Evitar además un acelerador en JMenuItem impide que una sola pulsación recorra dos rutas.
        view.add(item("Pantalla completa", null, this::toggleFullscreen));
        JMenu help = menu("Ayuda");
        help.add(item("Acerca de", null, () -> ArcadeDialogs.info(this, "Acerca de",
                "SPACE INVADERS CU2\nProyecto final · Programación Avanzada\nBUAP · Facultad de Ciencias de la Computación\n\n"
                        + "Datos guardados en:\n" + ctx.scores().getDataFile().toAbsolutePath())));
        bar.add(game); bar.add(view); bar.add(help);
        return bar;
    }

    private JMenu menu(String text) { JMenu m = new JMenu(text); m.setFont(Theme.font(12f)); return m; }

    private JMenuItem item(String text, KeyStroke key, Runnable action) {
        JMenuItem it = new JMenuItem(text);
        it.setFont(Theme.font(12f));
        if (key != null) it.setAccelerator(key);
        it.addActionListener(e -> action.run());
        return it;
    }

    private void installIcon() {
        Image icon = ctx.resources().getImage("/images/icon.png");
        setIconImage(icon);
        try {
            if (Taskbar.isTaskbarSupported() && Taskbar.getTaskbar().isSupported(Taskbar.Feature.ICON_IMAGE)) Taskbar.getTaskbar().setIconImage(icon);
        } catch (UnsupportedOperationException | SecurityException ignored) { /* icono del Dock no disponible */ }
    }

    private void installQuitHandler() {   // Cmd+Q en macOS
        try {
            if (Desktop.isDesktopSupported() && Desktop.getDesktop().isSupported(Desktop.Action.APP_QUIT_HANDLER)) {
                Desktop.getDesktop().setQuitHandler((e, r) -> { router.shutdown(); r.performQuit(); });
            }
        } catch (UnsupportedOperationException | SecurityException ignored) { /* sin manejador de salida del sistema */ }
    }
}

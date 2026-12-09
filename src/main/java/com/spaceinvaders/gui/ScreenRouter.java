package com.spaceinvaders.gui;

import com.spaceinvaders.game.GameResult;
import com.spaceinvaders.managers.AppContext;

import javax.swing.*;
import java.awt.*;
import java.util.EnumMap;
import java.util.Map;
import java.util.function.Consumer;

/**
 * Contenedor principal de pantallas (CardLayout) y coordinador de la navegación. Implementa {@link Navigator}
 * y aplica un fundido discreto entre pantallas con un {@code javax.swing.Timer}. No depende de ninguna
 * ventana: {@link MainFrame} sólo aporta el marco, el menú y el icono.
 */
public class ScreenRouter implements Navigator {
    private enum Fade { IDLE, OUT, IN }

    private final AppContext ctx;
    private final Runnable closeWindow;
    private final CardLayout cards = new TransitionPanel.StageLayout();
    private final TransitionPanel root = new TransitionPanel(cards);
    private final Map<Screen, JComponent> screens = new EnumMap<>(Screen.class);
    private final GamePanel gamePanel;
    private final PausePanel pausePanel;
    private final OptionsPanel optionsPanel;
    private final GameOverPanel gameOverPanel;
    private final Timer fadeTimer;
    private Consumer<Screen> screenListener = s -> { };
    private Dialogs dialogs = Dialogs.ARCADE;
    private Screen current, visual;         // current = destino lógico; visual = pantalla realmente mostrada
    private Screen target;
    private Fade fade = Fade.IDLE;
    private double fadeValue;
    private long lastNs;
    private boolean transitionsEnabled = true;
    private int lastPlayers = 1;

    /** @param closeWindow acción que cierra la ventana y termina el programa (la proporciona MainFrame) */
    @SuppressWarnings("this-escape")
    public ScreenRouter(AppContext ctx, Runnable closeWindow) {
        this.ctx = ctx;
        this.closeWindow = closeWindow;
        gamePanel = new GamePanel(ctx, this);
        pausePanel = new PausePanel(ctx, this);
        optionsPanel = new OptionsPanel(ctx, this);
        gameOverPanel = new GameOverPanel(ctx, this);
        screens.put(Screen.MENU, new MenuPanel(ctx, this));
        screens.put(Screen.MODE_SELECT, new ModeSelectPanel(ctx, this));
        screens.put(Screen.GAME, gamePanel);
        screens.put(Screen.PAUSE, pausePanel);
        screens.put(Screen.INSTRUCTIONS, new InstructionsPanel(ctx, this));
        screens.put(Screen.SCORES, new ScoresPanel(ctx, this));
        screens.put(Screen.OPTIONS, optionsPanel);
        screens.put(Screen.GAME_OVER, gameOverPanel);
        screens.forEach((s, c) -> root.add(c, s.name()));
        fadeTimer = new Timer(15, e -> fadeTick());
    }

    public JPanel getRoot() { return root; }
    /** Devuelve el foco al juego (tras cambiar entre ventana y pantalla completa). */
    public void refocus() { if (visual == Screen.GAME) gamePanel.requestFocusInWindow(); }
    /** Pantalla de destino actual (la visible puede ir unos milisegundos por detrás durante el fundido). */
    public Screen getCurrentScreen() { return current; }
    public boolean isTransitioning() { return fade != Fade.IDLE; }
    public double getFadeLevel() { return root.getFade(); }
    public GamePanel getGamePanel() { return gamePanel; }
    public int getLastPlayers() { return lastPlayers; }
    public void setScreenListener(Consumer<Screen> l) { this.screenListener = l; }
    public void setDialogs(Dialogs d) { this.dialogs = d; }
    /** Permite desactivar los fundidos (útil en pruebas automáticas). */
    public void setTransitionsEnabled(boolean on) { this.transitionsEnabled = on; }

    /** Inicia la música y muestra el menú principal. */
    public void start() {
        ctx.sound().startMusic();
        go(Screen.MENU);
    }

    // ------------------------------------------------------------ cambio de pantalla con fundido
    private void go(Screen next) {
        current = next;
        screenListener.accept(next);
        ctx.sound().setMusicDucked(next == Screen.PAUSE);
        if (next != Screen.GAME && next != Screen.PAUSE) ctx.sound().setMusicState(com.spaceinvaders.audio.MusicState.MENU);   // menús: tema tranquilo
        if (!transitionsEnabled || visual == null || next == visual) { switchTo(next); return; }
        target = next;
        if (fade != Fade.OUT) { fade = Fade.OUT; lastNs = System.nanoTime(); fadeTimer.start(); }
    }

    private void fadeTick() {
        long now = System.nanoTime();
        double dt = Math.min(0.05, (now - lastNs) / 1e9);
        lastNs = now;
        if (fade == Fade.OUT) {
            fadeValue += dt / 0.12;
            if (fadeValue >= 1) { fadeValue = 1; switchTo(target); fade = Fade.IN; }
        } else if (fade == Fade.IN) {
            fadeValue -= dt / 0.16;
            if (fadeValue <= 0) { fadeValue = 0; fade = Fade.IDLE; fadeTimer.stop(); }
        }
        root.setFade(fadeValue);
    }

    private void switchTo(Screen next) {
        if (visual != null && screens.get(visual) instanceof ScreenLifecycle old) old.onHide();
        visual = next;
        cards.show(root, next.name());
        if (screens.get(next) instanceof ScreenLifecycle sc) sc.onShow();
        if (next == Screen.GAME) gamePanel.requestFocusInWindow();
    }

    // ------------------------------------------------------------ Navigator
    @Override public void goTo(Screen screen) { go(screen); }
    @Override public void showMenu() { gamePanel.stop(); go(Screen.MENU); }
    @Override public void showModeSelect() { go(Screen.MODE_SELECT); }

    @Override public void startGame(int players) {
        lastPlayers = players;
        gamePanel.startNewGame(players);
        go(Screen.GAME);
    }

    @Override public void restartGame() { startGame(lastPlayers); }

    @Override public void pauseGame() {
        if (current != Screen.GAME || visual != Screen.GAME || !gamePanel.isRunning()) return;
        gamePanel.pause();
        pausePanel.setSnapshot(gamePanel.snapshot());
        pausePanel.setMode(lastPlayers);
        go(Screen.PAUSE);
    }

    @Override public void resumeGame() { go(Screen.GAME); }
    @Override public void showInstructions() { go(Screen.INSTRUCTIONS); }
    @Override public void showScores() { go(Screen.SCORES); }
    @Override public void showOptions(Screen backTarget) { optionsPanel.setBackTarget(backTarget); go(Screen.OPTIONS); }

    @Override public void showGameOver(GameResult result) {
        gameOverPanel.showResult(result);
        go(Screen.GAME_OVER);
    }

    @Override public void showError(String title, String message) { dialogs.error(root, title, message); }
    @Override public boolean confirm(String title, String message) { return dialogs.confirm(root, title, message); }

    /** Pide confirmación y, si el usuario acepta, libera recursos y cierra la aplicación. */
    @Override public void exit() {
        if (current == Screen.GAME) pauseGame();
        if (dialogs.confirm(root, "Salir", "¿Seguro que quieres salir de SPACE INVADERS CU2?")) {
            try {
                shutdown();
            } finally {
                closeWindow.run();
            }
        }
    }

    /** Detiene el juego y libera el audio. */
    public void shutdown() {
        fadeTimer.stop();
        gamePanel.stop();
        ctx.sound().shutdown();
    }
}

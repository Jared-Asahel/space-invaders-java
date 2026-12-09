package com.spaceinvaders.gui;

import com.spaceinvaders.audio.GameAudioAdapter;
import com.spaceinvaders.config.GameConfig;
import com.spaceinvaders.game.*;
import com.spaceinvaders.managers.AppContext;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.util.HashSet;
import java.util.Random;
import java.util.Set;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Panel de juego: contiene el bucle (Timer de Swing a ~60 FPS con paso variable medido en segundos), recoge el
 * teclado con Key Bindings y el ratón con MouseListener, y delega la simulación en {@link GameEngine} y el
 * dibujo en {@link GameRenderer}. {@code paintComponent} sólo dibuja; la lógica avanza en {@link #tick()}.
 *
 * <p>Teclas: se guarda el estado de cada tecla por separado, así dos jugadores pueden pulsar a la vez sin que
 * soltar una tecla cancele a otra. 1 jugador: ←/→ (o A/D) y Espacio; habilidades Z (disparo cargado, mantener y soltar),
 * X (bomba) y C (esquiva). 2 jugadores: J1 A/D + F con Q/E/R; J2 ←/→ + Espacio con ↑/Enter/↓.
 * En la pantalla de victoria de sector, Enter, Espacio o un clic en el botón continúan la campaña.</p>
 */
public class GamePanel extends JPanel implements ScreenLifecycle {
    private static final Logger LOG = Logger.getLogger(GamePanel.class.getName());
    private static final String[] KEYS = {"LEFT", "RIGHT", "A", "D", "SPACE", "F", "Z", "X", "C", "Q", "E", "R", "UP", "DOWN", "ENTER", "1", "2", "3", "T"};

    private final AppContext ctx;
    private final Navigator nav;
    private final GameRenderer renderer;
    private final GameAudioAdapter audio;
    private final Timer loop;
    private final Set<String> down = new HashSet<>();
    private GameEngine engine;
    private long last;
    private GameResult pendingResult;

    public GamePanel(AppContext ctx, Navigator nav) {
        this.ctx = ctx; this.nav = nav;
        this.renderer = new GameRenderer(ctx.resources());
        this.audio = new GameAudioAdapter(ctx.sound());
        setPreferredSize(new Dimension(GameConfig.WIDTH, GameConfig.HEIGHT));
        setBackground(Theme.BG);
        setFocusable(true);
        setDoubleBuffered(true);
        loop = new Timer(16, e -> tick());
        loop.setCoalesce(true);
        installKeyBindings();
        installMouse();
        startNewGame(1);
    }

    // ------------------------------------------------------------ ciclo de la partida
    /** Crea un motor nuevo con la dificultad y el récord actuales para 1 ó 2 jugadores. */
    public final void startNewGame(int players) {
        ctx.sound().stopUfo();
        // Siempre se crea un motor completamente nuevo: no puede quedar nada del jefe, drones, barras ni estados de la partida anterior.
        // La propiedad -Dsi.startSector=N (solo para pruebas/demostración) permite empezar en otro sector.
        int sector = Math.max(1, Math.min(99, Integer.getInteger("si.startSector", 1)));
        engine = new GameEngine(ctx.scores().getSettings().getDifficulty(), ctx.scores().getHighScore(), new Random(), players, sector);
        renderer.reset();
        engine.setKnownProgress(ctx.scores().getSectorRanks(), ctx.scores().getMedals());
        pendingResult = null;
        down.clear();
        engine.setListener(new GameEventListener() {
            @Override public void onEvent(GameEvent event) { audio.handle(event); }
            @Override public void onGameOver(GameResult result) { pendingResult = result; }
            @Override public void onSectorEvaluated(com.spaceinvaders.game.SectorEvaluation ev, boolean campaignComplete) {
                try { ctx.scores().recordSector(ev, campaignComplete); }          // rangos y medallas se guardan al terminar cada sector
                catch (RuntimeException | com.spaceinvaders.exceptions.ScorePersistenceException ex) { LOG.log(Level.WARNING, "No se pudo guardar la evaluación del sector", ex); }
            }
        });
    }

    public boolean isRunning() { return loop.isRunning(); }
    public GameEngine getEngine() { return engine; }
    public int getPlayerCount() { return engine.getPlayerCount(); }

    @Override public void onShow() { resume(); }
    @Override public void onHide() { loop.stop(); }

    public void resume() {
        down.clear();
        syncInput();
        last = System.nanoTime();
        loop.start();
        if (engine.getUfo() != null) ctx.sound().startUfo();
        requestFocusInWindow();
    }

    public void pause() { loop.stop(); down.clear(); syncInput(); ctx.sound().stopUfo(); }
    public void stop() { loop.stop(); ctx.sound().stopUfo(); }

    /** Un paso del bucle: avanza la lógica y las animaciones, y pide repintar. */
    private void tick() {
        long now = System.nanoTime();
        double dt = Math.min(0.05, (now - last) / 1e9);
        last = now;
        try {
            engine.update(dt);
            renderer.tick(dt, engine);
            ctx.sound().setMusicState(com.spaceinvaders.audio.MusicDirector.stateFor(engine));      // música adaptativa según oleada, jefe y fase
        } catch (RuntimeException ex) {
            // Cualquier fallo inesperado del motor se registra y se devuelve al menú en vez de cerrar el programa
            LOG.log(Level.SEVERE, "Error en el bucle de juego", ex);
            stop();
            nav.showError("Error en el juego", "Ocurrió un error inesperado: " + ex.getMessage() + "\nSe volverá al menú principal.");
            nav.showMenu();
            return;
        } finally {
            repaint();
        }
        if (pendingResult != null) {
            GameResult r = pendingResult;
            pendingResult = null;
            stop();
            nav.showGameOver(r);
        }
    }

    /** Captura la imagen actual del campo de juego (siempre a 800x720; se usa de fondo en la pantalla de pausa). */
    public BufferedImage snapshot() {
        BufferedImage img = new BufferedImage(GameConfig.WIDTH, GameConfig.HEIGHT, BufferedImage.TYPE_INT_RGB);
        Graphics2D g = img.createGraphics();
        renderer.render(g, engine, GameConfig.WIDTH, GameConfig.HEIGHT);
        g.dispose();
        return img;
    }

    /** Factor de escala uniforme que ajusta el campo lógico (800x720) al panel; en ventana normal vale 1. */
    private double scale() { return Math.max(0.1, Math.min(getWidth() / (double) GameConfig.WIDTH, getHeight() / (double) GameConfig.HEIGHT)); }
    private double offsetX() { return (getWidth() - GameConfig.WIDTH * scale()) / 2.0; }
    private double offsetY() { return (getHeight() - GameConfig.HEIGHT * scale()) / 2.0; }

    /** Convierte un punto del panel (píxeles reales) a coordenadas del campo lógico, para ratón en pantalla completa. */
    private Point toField(Point p) {
        double s = scale();
        return new Point((int) Math.round((p.x - offsetX()) / s), (int) Math.round((p.y - offsetY()) / s));
    }

    @Override protected void paintComponent(Graphics g0) {
        super.paintComponent(g0);                                  // barras laterales/superiores con el color de fondo
        Graphics2D g = (Graphics2D) g0.create();
        double s = scale();
        g.translate(offsetX(), offsetY());
        g.scale(s, s);
        g.clipRect(0, 0, GameConfig.WIDTH, GameConfig.HEIGHT);     // el juego nunca se dibuja fuera de su campo
        renderer.render(g, engine, GameConfig.WIDTH, GameConfig.HEIGHT);
        g.dispose();
    }

    // ------------------------------------------------------------ entrada
    /** Traduce las teclas pulsadas a las entradas de cada jugador según el modo. */
    private void syncInput() {
        if (engine.getPlayerCount() == 1) {
            InputState in = engine.getInput(0);
            in.left = down.contains("LEFT") || down.contains("A");
            in.right = down.contains("RIGHT") || down.contains("D");
            in.fire = down.contains("SPACE");
            in.charge = down.contains("Z"); in.bomb = down.contains("X"); in.dash = down.contains("C");
        } else {
            InputState p1 = engine.getInput(0), p2 = engine.getInput(1);
            p1.left = down.contains("A"); p1.right = down.contains("D"); p1.fire = down.contains("F");
            p2.left = down.contains("LEFT"); p2.right = down.contains("RIGHT"); p2.fire = down.contains("SPACE");
            p1.charge = down.contains("Q"); p1.bomb = down.contains("E"); p1.dash = down.contains("R");
            p2.charge = down.contains("UP"); p2.bomb = down.contains("ENTER"); p2.dash = down.contains("DOWN");
        }
    }

    /**
     * Teclas de las pantallas de campaña. Selección de mejora: 1 jugador ←/→ (o A/D) + Espacio/Enter o 1-2-3; 2 jugadores: J1 A/D + F, J2 ←/→ + Espacio/Enter.
     * Victoria de sector: Enter/Espacio continúan (en la conclusión: modo infinito) y T termina la campaña y guarda el resultado.
     */
    private void menuKey(String key) {
        GameEngine.Phase ph = engine.getPhase();
        if (ph == GameEngine.Phase.UPGRADE_CHOICE) {
            boolean one = engine.getPlayerCount() == 1;
            switch (key) {
                case "LEFT" -> engine.moveUpgradeCursor(one ? 0 : 1, -1);
                case "RIGHT" -> engine.moveUpgradeCursor(one ? 0 : 1, 1);
                case "A" -> engine.moveUpgradeCursor(0, -1);
                case "D" -> engine.moveUpgradeCursor(0, 1);
                case "SPACE", "ENTER" -> engine.confirmUpgrade(one ? 0 : 1);
                case "F" -> engine.confirmUpgrade(0);
                case "1", "2", "3" -> engine.selectUpgrade(firstUndecided(), Integer.parseInt(key) - 1);
                default -> { }
            }
        } else if (ph == GameEngine.Phase.SECTOR_CLEAR) {
            if (key.equals("ENTER") || key.equals("SPACE")) engine.continueCampaign();
            else if (key.equals("T")) engine.endCampaign();
        }
    }

    /** Jugador al que le toca elegir con el ratón o con los números: el primero que aún no ha confirmado. */
    private int firstUndecided() {
        for (int i = 0; i < engine.getPlayerCount(); i++) if (!engine.isUpgradeDone(i)) return i;
        return 0;
    }

    private void installKeyBindings() {
        InputMap in = getInputMap(WHEN_IN_FOCUSED_WINDOW);
        ActionMap am = getActionMap();
        for (String key : KEYS) {
            in.put(KeyStroke.getKeyStroke("pressed " + key), "p" + key);
            in.put(KeyStroke.getKeyStroke("released " + key), "r" + key);
            am.put("p" + key, new AbstractAction() { @Override public void actionPerformed(ActionEvent e) {
                down.add(key); syncInput();
                menuKey(key);
            } });
            am.put("r" + key, new AbstractAction() { @Override public void actionPerformed(ActionEvent e) { down.remove(key); syncInput(); } });
        }
        for (String key : new String[]{"P", "ESCAPE"}) in.put(KeyStroke.getKeyStroke("pressed " + key), "pause");
        am.put("pause", new AbstractAction() { @Override public void actionPerformed(ActionEvent e) { nav.pauseGame(); } });
    }

    private void installMouse() {
        addMouseListener(new MouseAdapter() {
            @Override public void mouseClicked(MouseEvent e) {
                requestFocusInWindow();
                Point pt = toField(e.getPoint());
                if (GamePanelGeometry.PAUSE.contains(pt)) nav.pauseGame();
                else if (engine.getPhase() == GameEngine.Phase.SECTOR_CLEAR) {
                    if (engine.isCampaignComplete()) {
                        if (GamePanelGeometry.CONTINUE_INFINITE.contains(pt)) engine.continueCampaign();
                        else if (GamePanelGeometry.FINISH.contains(pt)) engine.endCampaign();
                    } else if (GamePanelGeometry.CONTINUE.contains(pt)) engine.continueCampaign();
                } else if (engine.getPhase() == GameEngine.Phase.UPGRADE_CHOICE) {
                    for (int i = 0; i < GamePanelGeometry.UPGRADE_CARDS.length; i++)
                        if (GamePanelGeometry.UPGRADE_CARDS[i].contains(pt)) engine.selectUpgrade(firstUndecided(), i);
                }
            }
        });
        addMouseMotionListener(new MouseMotionAdapter() {
            @Override public void mouseMoved(MouseEvent e) {
                Point pt = toField(e.getPoint());
                boolean hand = GamePanelGeometry.PAUSE.contains(pt);
                if (engine.getPhase() == GameEngine.Phase.SECTOR_CLEAR)
                    hand |= engine.isCampaignComplete() ? GamePanelGeometry.CONTINUE_INFINITE.contains(pt) || GamePanelGeometry.FINISH.contains(pt) : GamePanelGeometry.CONTINUE.contains(pt);
                if (engine.getPhase() == GameEngine.Phase.UPGRADE_CHOICE)
                    for (Rectangle r : GamePanelGeometry.UPGRADE_CARDS) hand |= r.contains(pt);
                setCursor(Cursor.getPredefinedCursor(hand ? Cursor.HAND_CURSOR : Cursor.DEFAULT_CURSOR));
            }
        });
    }
}

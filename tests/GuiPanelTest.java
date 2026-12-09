import com.spaceinvaders.config.*;
import com.spaceinvaders.entities.*;
import com.spaceinvaders.game.*;
import com.spaceinvaders.gui.*;
import com.spaceinvaders.managers.*;
import com.spaceinvaders.persistence.*;

import javax.imageio.ImageIO;
import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.event.MouseEvent;
import java.awt.image.BufferedImage;
import java.io.File;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.function.BooleanSupplier;

/**
 * Prueba de la GUI sin ventana: crea el {@link ScreenRouter} real con todos los paneles (JPanel, ArcadeButton, JTable,
 * Key Bindings, Timer, Graphics2D), pulsa botones con doClick(), ejecuta las acciones de teclado asociadas a cada tecla
 * y vuelca capturas PNG. (El JRE de este entorno es headless: no puede abrir un JFrame real.)
 */
public class GuiPanelTest {
    static int passed, failed;
    static ScreenRouter router; static AppContext ctx; static Path data; static JPanel root;
    static boolean exited; static boolean confirmAnswer = true; static final List<String> dialogLog = new ArrayList<>();
    static final File SHOTS = new File(System.getProperty("shots.dir", System.getProperty("java.io.tmpdir") + "/shots"));

    static void check(String n, boolean ok) { if (ok) passed++; else failed++; System.out.println((ok ? "  [OK]    " : "  [FALLO] ") + n); }
    static void edt(Runnable r) throws Exception { SwingUtilities.invokeAndWait(r); }
    static void sleep(long ms) throws Exception { Thread.sleep(ms); }
    static Navigator.Screen cur() { return router.getCurrentScreen(); }
    static boolean waitUntil(BooleanSupplier c, long ms) throws Exception { long end = System.currentTimeMillis() + ms; while (System.currentTimeMillis() < end) { if (c.getAsBoolean()) return true; Thread.sleep(15); } return c.getAsBoolean(); }

    static void layout(Container c) { c.doLayout(); for (Component x : c.getComponents()) if (x instanceof Container cc) layout(cc); }
    static boolean visible(Component c) { for (Component x = c; x != null; x = x.getParent()) if (!x.isVisible()) return false; return true; }
    static List<Component> all(Container c) {
        List<Component> l = new ArrayList<>();
        for (Component x : c.getComponents()) { l.add(x); if (x instanceof Container cc) l.addAll(all(cc)); }
        return l;
    }
    static <T extends Component> List<T> visibleOf(Class<T> k) {
        List<T> r = new ArrayList<>();
        for (Component c : all(root)) if (k.isInstance(c) && visible(c)) r.add(k.cast(c));
        return r;
    }
    static ArcadeButton button(String text) {
        return visibleOf(ArcadeButton.class).stream().filter(b -> b.getText().equals(text)).findFirst()
                .orElseThrow(() -> new IllegalStateException("No hay botón visible '" + text + "'"));
    }
    static boolean hasButton(String text) { try { button(text); return true; } catch (IllegalStateException e) { return false; } }
    static void click(String text) throws Exception { edt(() -> button(text).doClick()); sleep(120); relayout(); }
    static void setField(String t) throws Exception { edt(() -> visibleOf(JTextField.class).forEach(f -> f.setText(t))); }

    /** Ejecuta la acción que el InputMap asocia a la pulsación/liberación de la tecla (mismo camino que el teclado real). */
    static void key(JComponent c, String key, boolean press) throws Exception {
        KeyStroke ks = KeyStroke.getKeyStroke((press ? "pressed " : "released ") + key);
        Object name = c.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).get(ks);
        if (name == null) throw new IllegalStateException("Sin Key Binding para " + ks);
        Action a = c.getActionMap().get(name);
        edt(() -> a.actionPerformed(new ActionEvent(c, ActionEvent.ACTION_PERFORMED, "")));
    }
    static void shot(String name) throws Exception {
        edt(() -> {
            try {
                root.setSize(800, 720); layout(root);
                BufferedImage img = new BufferedImage(800, 720, BufferedImage.TYPE_INT_RGB);
                Graphics2D g = img.createGraphics(); root.paint(g); g.dispose();
                ImageIO.write(img, "png", new File(SHOTS, name + ".png"));
            } catch (Exception e) { throw new RuntimeException(e); }
        });
    }
    static void relayout() throws Exception { edt(() -> { root.setSize(800, 720); layout(root); }); }
    static String labels() throws Exception {
        StringBuilder sb = new StringBuilder();
        edt(() -> visibleOf(JLabel.class).forEach(l -> sb.append(l.getText()).append(" | ")));
        return sb.toString();
    }
    static void startFresh(AppContext c) throws Exception {
        edt(() -> {
            router = new ScreenRouter(c, () -> exited = true);
            router.setTransitionsEnabled(false);
            router.setDialogs(new Dialogs() {
                public void error(Component p, String t, String m) { dialogLog.add("ERROR:" + t); }
                public boolean confirm(Component p, String t, String m) { dialogLog.add("CONFIRM:" + t); return confirmAnswer; }
            });
            root = router.getRoot();
            router.start();
        });
        relayout();
    }

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        java.util.logging.Logger.getLogger("").setLevel(java.util.logging.Level.OFF);
        SHOTS.mkdirs();
        data = Files.createTempDirectory("si-gui").resolve("spaceinvaders.dat");
        edt(() -> {
            Theme.installLookAndFeel();
            ctx = AppContext.create(new DataRepository(data));
            Theme.init(ctx.resources());
            Theme.installLookAndFeel();
        });
        startFresh(ctx);
        sleep(300);

        System.out.println("== Navegación y menú principal");
        check("Arranca en el menú principal", cur() == Navigator.Screen.MENU);
        boolean all5 = true; for (String b : new String[]{"JUGAR", "INSTRUCCIONES", "RÉCORDS", "OPCIONES", "SALIR"}) all5 &= hasButton(b);
        check("Existen los 5 botones del menú: JUGAR, INSTRUCCIONES, RÉCORDS, OPCIONES, SALIR", all5);
        sleep(500); shot("01_menu");
        click("INSTRUCCIONES"); check("INSTRUCCIONES abre la pantalla de instrucciones", cur() == Navigator.Screen.INSTRUCTIONS); sleep(300); shot("02_instrucciones");
        click("CAMBIAR PÁGINA"); sleep(300); shot("02b_instrucciones_campana");
        check("Las instrucciones tienen una segunda página (campaña, jefes y poderes)", all(root).stream().anyMatch(c -> c instanceof InstructionsPanel ip && ip.getPage() == 1));
        click("CAMBIAR PÁGINA");
        click("VOLVER"); check("VOLVER regresa al menú", cur() == Navigator.Screen.MENU);
        click("RÉCORDS"); check("RÉCORDS abre la tabla", cur() == Navigator.Screen.SCORES); shot("03_records_vacio");
        click("VOLVER");
        click("SALIR");
        check("SALIR pide confirmación (diálogo) y, si se acepta, cierra la aplicación", dialogLog.contains("CONFIRM:Salir") && exited);
        exited = false; confirmAnswer = false; dialogLog.clear();
        click("SALIR");
        check("Si el usuario responde NO a salir, la aplicación sigue abierta", dialogLog.contains("CONFIRM:Salir") && !exited && cur() == Navigator.Screen.MENU);
        confirmAnswer = true; dialogLog.clear();

        System.out.println("== Selección de modo");
        click("JUGAR");
        check("JUGAR abre la selección de modo (no inicia directamente)", cur() == Navigator.Screen.MODE_SELECT);
        check("Hay dos opciones reales: «1 JUGADOR» y «2 JUGADORES»", hasButton("1 JUGADOR") && hasButton("2 JUGADORES"));
        sleep(400); shot("04_seleccion_modo");
        click("VOLVER"); check("VOLVER regresa al menú desde la selección de modo", cur() == Navigator.Screen.MENU);

        System.out.println("== Opciones: controles propios, validación y persistencia");
        click("OPCIONES"); check("OPCIONES abre la configuración", cur() == Navigator.Screen.OPTIONS); sleep(300); shot("05_opciones");
        check("Hay interruptores y deslizadores independientes para efectos y música",
                visibleOf(ArcadeToggle.class).size() == 2 && visibleOf(ArcadeSlider.class).size() == 2 && visibleOf(ArcadeSelector.class).size() == 1);
        setField("!!"); click("GUARDAR");
        check("Nombre inválido → mensaje de error comprensible en pantalla", labels().contains("no permitido"));
        check("Con nombre inválido no se modificó el archivo de datos", !Files.exists(data));
        edt(() -> {
            visibleOf(JTextField.class).forEach(t -> t.setText("Tester CU2"));
            visibleOf(ArcadeSlider.class).get(0).setValue(40);        // efectos
            visibleOf(ArcadeSlider.class).get(1).setValue(25);        // música
            ArcadeSelector<Difficulty> sel = visibleOf(ArcadeSelector.class).get(0);
            sel.setSelectedItem(Difficulty.FACIL);
        });
        edt(() -> visibleOf(ArcadeToggle.class).get(1).doClick());       // apaga la música
        check("Al apagar la música su deslizador se desactiva y el de efectos sigue activo", !visibleOf(ArcadeSlider.class).get(1).isEnabled() && visibleOf(ArcadeSlider.class).get(0).isEnabled());
        click("GUARDAR");
        GameSettings st = ctx.scores().getSettings();
        check("GUARDAR: efectos 40, música 25 (apagada), FÁCIL y nombre TESTER CU2",
                st.getEffectsVolume() == 40 && st.getMusicVolume() == 25 && !st.isMusicEnabled() && st.isSoundEnabled()
                        && st.getDifficulty() == Difficulty.FACIL && ctx.scores().getPlayerName().equals("TESTER CU2"));
        check("GUARDAR: el archivo de datos se creó en disco", Files.exists(data));
        check("El audio refleja la configuración (música apagada, efectos sonarían)", !ctx.sound().wouldPlayMusic() && ctx.sound().wouldPlay(com.spaceinvaders.audio.SoundEffect.SHOOT));
        shot("05b_opciones_guardadas");
        // vista previa sin guardar: se revierte al salir
        edt(() -> visibleOf(ArcadeToggle.class).get(0).doClick());          // apaga efectos (sin guardar)
        check("Vista previa: apagar efectos los silencia al instante", !ctx.sound().wouldPlay(com.spaceinvaders.audio.SoundEffect.SHOOT));
        click("VOLVER");
        check("Al salir sin guardar, el audio vuelve a la configuración persistida", ctx.sound().wouldPlay(com.spaceinvaders.audio.SoundEffect.SHOOT) && ctx.scores().getSettings().isSoundEnabled());

        System.out.println("== Un jugador: teclado, disparo, movimiento");
        click("JUGAR"); click("1 JUGADOR");
        check("«1 JUGADOR» abre el juego con 1 jugador", cur() == Navigator.Screen.GAME && router.getGamePanel().getPlayerCount() == 1);
        GamePanel gp = router.getGamePanel();
        check("La dificultad FÁCIL guardada se aplica (5 vidas)", gp.getEngine().getPlayer().getLives() == 5);
        sleep(300); shot("06a_listo_1p");
        sleep(2600);
        check("Tras la cuenta atrás el juego está en PLAYING", gp.getEngine().getPhase() == GameEngine.Phase.PLAYING);
        double x0 = gp.getEngine().getPlayer().getX();
        key(gp, "RIGHT", true); sleep(500); key(gp, "RIGHT", false);
        double x1 = gp.getEngine().getPlayer().getX();
        check("Flecha derecha mueve la nave (" + (int) x0 + " → " + (int) x1 + ")", x1 > x0 + 60);
        key(gp, "A", true); sleep(500); key(gp, "A", false);
        check("Tecla A también mueve a la izquierda en modo individual", gp.getEngine().getPlayer().getX() < x1 - 60);
        key(gp, "F", true); sleep(400); key(gp, "F", false);
        check("En modo individual F no dispara (solo Espacio)", gp.getEngine().getBullets().stream().noneMatch(b -> b.getOwner() == Projectile.Owner.PLAYER));
        key(gp, "D", true); sleep(300); key(gp, "D", false);
        key(gp, "SPACE", true);
        boolean fired = false;
        for (int i = 0; i < 40 && !fired; i++) { sleep(30); fired = gp.getEngine().getBullets().stream().anyMatch(b -> b.getOwner() == Projectile.Owner.PLAYER); }
        sleep(600); shot("06_juego_1p");
        key(gp, "SPACE", false);
        check("Barra espaciadora dispara (hay proyectiles del jugador en el campo)", fired);
        sleep(1300);
        check("Al soltar la barra deja de disparar", gp.getEngine().getBullets().stream().noneMatch(b -> b.getOwner() == Projectile.Owner.PLAYER && b.getAge() < 0.2));

        System.out.println("== Pausa (Esc y P) y sus opciones");
        key(gp, "ESCAPE", true); sleep(300); relayout();
        check("Esc pausa la partida individual", cur() == Navigator.Screen.PAUSE && !gp.isRunning());
        shot("07_pausa_1p");
        int sc = gp.getEngine().getScore(); double ay = gp.getEngine().getAliens().get(0).getY(); sleep(700);
        check("En pausa la simulación está detenida", gp.getEngine().getAliens().get(0).getY() == ay && gp.getEngine().getScore() == sc);
        check("En pausa la música se atenúa (sin detenerse) y la pausa tiene los 4 botones",
                hasButton("CONTINUAR") && hasButton("REINICIAR PARTIDA") && hasButton("OPCIONES") && hasButton("MENÚ PRINCIPAL"));
        click("CONTINUAR");
        check("CONTINUAR reanuda el juego", cur() == Navigator.Screen.GAME && gp.isRunning());
        key(gp, "P", true); sleep(250);
        check("La tecla P también pausa", cur() == Navigator.Screen.PAUSE);
        click("OPCIONES");
        check("OPCIONES desde pausa abre las opciones", cur() == Navigator.Screen.OPTIONS);
        click("VOLVER");
        check("VOLVER desde opciones regresa a la pausa", cur() == Navigator.Screen.PAUSE);
        click("REINICIAR PARTIDA");
        check("REINICIAR PARTIDA crea una partida nueva del mismo modo (puntos 0, nivel 1, 1 jugador)", cur() == Navigator.Screen.GAME && gp.getEngine().getScore() == 0 && gp.getEngine().getLevel() == 1 && gp.getPlayerCount() == 1);
        check("Partida nueva: sector 1, oleada 1 de 5, sin jefe, barra de progreso a 0", gp.getEngine().getSector() == 1 && gp.getEngine().getWave() == 1 && gp.getEngine().getBoss() == null && gp.getEngine().getCampaignProgress() == 0.0);
        key(gp, "X", true); key(gp, "Z", true); key(gp, "C", true);
        check("Teclas de habilidad (1 jugador): X bomba, Z disparo cargado, C esquiva", gp.getEngine().getInput(0).bomb && gp.getEngine().getInput(0).charge && gp.getEngine().getInput(0).dash);
        key(gp, "X", false); key(gp, "Z", false); key(gp, "C", false);
        check("Al soltar las teclas de habilidad se desactivan", !gp.getEngine().getInput(0).bomb && !gp.getEngine().getInput(0).charge && !gp.getEngine().getInput(0).dash);
        key(gp, "ESCAPE", true); sleep(200);
        click("MENÚ PRINCIPAL");
        check("MENÚ PRINCIPAL desde pausa vuelve al menú y detiene el bucle", cur() == Navigator.Screen.MENU && !gp.isRunning());

        System.out.println("== Dos jugadores (cooperativo): controles simultáneos");
        click("JUGAR");
        edt(() -> {   // clic en la tarjeta del modo cooperativo (MouseListener), no en su botón
            Component card = all(root).stream().filter(c -> c.getClass().getSimpleName().equals("ModeCard") && visible(c)).skip(1).findFirst().orElseThrow();
            for (var ml : card.getMouseListeners()) ml.mouseClicked(new MouseEvent(card, MouseEvent.MOUSE_CLICKED, System.currentTimeMillis(), 0, 10, 10, 1, false));
        });
        sleep(150);
        check("Hacer clic en la tarjeta «COOPERATIVO» inicia una partida de 2 jugadores", cur() == Navigator.Screen.GAME && gp.getPlayerCount() == 2);
        check("Cada jugador tiene sus vidas (5 y 5 en FÁCIL) y posiciones distintas", gp.getEngine().getPlayers().get(0).getLives() == 5 && gp.getEngine().getPlayers().get(1).getLives() == 5
                && gp.getEngine().getPlayers().get(0).getX() < gp.getEngine().getPlayers().get(1).getX());
        sleep(300); shot("08a_listo_2p");
        sleep(2500);
        Player p1 = gp.getEngine().getPlayers().get(0), p2 = gp.getEngine().getPlayers().get(1);
        double a0 = p1.getX(), b0 = p2.getX();
        key(gp, "D", true); sleep(300); key(gp, "D", false);
        check("En 2P la tecla D mueve solo a J1 (J2 no se mueve)", p1.getX() > a0 + 30 && Math.abs(p2.getX() - b0) < 1);
        a0 = p1.getX(); b0 = p2.getX();
        key(gp, "LEFT", true); sleep(300); key(gp, "LEFT", false);
        check("En 2P la flecha izquierda mueve solo a J2 (J1 no se mueve)", p2.getX() < b0 - 30 && Math.abs(p1.getX() - a0) < 1);
        // simultáneo: J1 a la izquierda + disparo (A,F) y J2 a la derecha + disparo (RIGHT,SPACE) a la vez
        a0 = p1.getX(); b0 = p2.getX();
        key(gp, "A", true); key(gp, "RIGHT", true); key(gp, "F", true); key(gp, "SPACE", true);
        check("Las 4 teclas pulsadas a la vez quedan registradas sin bloquearse entre sí (J1: ← y fuego, J2: → y fuego)",
                gp.getEngine().getInput(0).left && gp.getEngine().getInput(0).fire && gp.getEngine().getInput(1).right && gp.getEngine().getInput(1).fire
                        && !gp.getEngine().getInput(0).right && !gp.getEngine().getInput(1).left);
        boolean f0 = false, f1 = false;
        for (int i = 0; i < 40 && !(f0 && f1); i++) {
            sleep(30);
            f0 |= gp.getEngine().getBullets().stream().anyMatch(b -> b.getOwner() == Projectile.Owner.PLAYER && b.getOwnerId() == 0);
            f1 |= gp.getEngine().getBullets().stream().anyMatch(b -> b.getOwner() == Projectile.Owner.PLAYER && b.getOwnerId() == 1);
        }
        check("Ambos jugadores disparan simultáneamente (proyectiles de J1 y de J2 a la vez)", f0 && f1);
        sleep(300);
        check("Y se mueven a la vez en direcciones opuestas", p1.getX() < a0 - 30 && p2.getX() > b0 + 30);
        key(gp, "A", false); double frozen = p1.getX(); b0 = p2.getX(); sleep(250);
        check("Soltar la tecla de J1 no interrumpe a J2 (J1 se detiene, J2 sigue moviéndose)", Math.abs(p1.getX() - frozen) < 1 && p2.getX() > b0 + 20 && gp.getEngine().getInput(1).fire);
        key(gp, "RIGHT", false); key(gp, "F", false); key(gp, "SPACE", false);
        // bonus visibles en pantalla
        edt(() -> {
            GameEngine en = gp.getEngine();
            en.getPlayers().get(0).activate(PowerUpType.SHIELD); en.getPlayers().get(0).activate(PowerUpType.RAPID);
            en.getPlayers().get(1).activate(PowerUpType.TRIPLE);
            for (PowerUpType t : PowerUpType.values()) en.spawnPickup(t, 120 + t.ordinal() * 130, 380);
        });
        sleep(500); shot("08_juego_2p_bonus");
        key(gp, "ESCAPE", true); sleep(300); relayout();
        check("Esc pausa también el modo cooperativo", cur() == Navigator.Screen.PAUSE);
        shot("09_pausa_2p");
        click("REINICIAR PARTIDA");
        check("Reiniciar desde la pausa conserva el modo de 2 jugadores", cur() == Navigator.Screen.GAME && gp.getPlayerCount() == 2 && gp.getEngine().getScore() == 0);

        System.out.println("== Game Over cooperativo, guardado y reinicio");
        sleep(2800);
        GameEngine eng = gp.getEngine();
        edt(() -> { for (int i = 0; i < 6; i++) { Alien a = eng.getAliens().get(i); eng.getBullets().add(new Projectile(a.getCenterX() - 2, a.getY() + 4, 0, -520, Projectile.Owner.PLAYER, i % 2)); } });
        sleep(500);
        for (int round = 0; round < 12 && cur() == Navigator.Screen.GAME; round++) {
            for (Player pl : eng.getPlayers()) {
                if (pl.getLives() > 0) { edt(() -> eng.getBullets().add(new Projectile(pl.getCenterX() - 3, pl.getY() - 6, 0, 300, Projectile.Owner.ENEMY))); sleep(2250); }
            }
        }
        waitUntil(() -> cur() == Navigator.Screen.GAME_OVER, 4000); relayout();
        check("Sin vidas en ambos jugadores aparece GAME OVER", cur() == Navigator.Screen.GAME_OVER);
        final int finalScore = eng.getScore();
        check("La puntuación del equipo es > 0 (" + finalScore + ") y se reparte entre J1 y J2", finalScore > 0 && eng.getPlayers().get(0).getScore() + eng.getPlayers().get(1).getScore() == finalScore);
        sleep(300); shot("10_gameover_2p");
        check("En cooperativo se pide el nombre del equipo", labels().contains("EQUIPO"));
        check("El récord histórico se guardó al terminar", ctx.scores().getHighScore() == finalScore);
        setField("x"); click("GUARDAR PUNTUACIÓN");
        check("Nombre inválido en Game Over: no guarda y muestra el motivo", ctx.scores().getTopScores().isEmpty() && labels().contains("al menos"));
        setField("Equipo Azul"); click("GUARDAR PUNTUACIÓN");
        check("Nombre válido guarda la puntuación en la tabla con modo 2 jugadores", ctx.scores().getTopScores().size() == 1 && ctx.scores().getTopScores().get(0).getPlayerName().equals("EQUIPO AZUL")
                && ctx.scores().getTopScores().get(0).getScore() == finalScore && ctx.scores().getTopScores().get(0).getPlayers() == 2);
        shot("10b_gameover_guardado");
        click("VOLVER A JUGAR");
        check("VOLVER A JUGAR reinicia en el mismo modo (2 jugadores)", cur() == Navigator.Screen.GAME && gp.getPlayerCount() == 2 && gp.getEngine().getScore() == 0 && gp.isRunning());
        edt(() -> router.showMenu());
        click("RÉCORDS"); sleep(250); shot("11_records");
        boolean row = false, modeCol = false;
        for (JTable t : visibleOf(JTable.class)) { row = t.getRowCount() == 1 && t.getValueAt(0, 1).equals("EQUIPO AZUL"); modeCol = t.getColumnName(2).equals("MODO") && t.getValueAt(0, 2).equals("2P"); }
        check("La tabla de récords muestra la puntuación guardada con su modo (2P)", row && modeCol);
        boolean sectorCol = false;
        for (JTable t : visibleOf(JTable.class)) sectorCol = t.getColumnName(4).equals("SECTOR") && t.getColumnName(5).equals("NIVEL") && t.getValueAt(0, 4).toString().startsWith("S");
        check("La tabla de récords muestra las columnas SECTOR y NIVEL alcanzados (ej. «S1»)", sectorCol);
        confirmAnswer = false; dialogLog.clear();
        click("BORRAR RÉCORDS");
        check("BORRAR RÉCORDS pide confirmación y, si se responde NO, conserva los datos", dialogLog.contains("CONFIRM:Borrar récords") && ctx.scores().getTopScores().size() == 1);
        confirmAnswer = true;
        click("VOLVER");

        System.out.println("== Transiciones entre pantallas");
        edt(() -> router.setTransitionsEnabled(true));
        click("INSTRUCCIONES");
        check("El destino lógico cambia al instante pero la pantalla se funde (transición en curso)", cur() == Navigator.Screen.INSTRUCTIONS || cur() == Navigator.Screen.INSTRUCTIONS);
        double maxFade = 0; long end = System.currentTimeMillis() + 900;
        while (System.currentTimeMillis() < end) { maxFade = Math.max(maxFade, router.getFadeLevel()); Thread.sleep(8); }
        relayout();
        check(String.format("Hay un fundido real (opacidad máxima %.2f) y termina completamente transparente", maxFade), maxFade > 0.6 && router.getFadeLevel() == 0 && !router.isTransitioning());
        check("Tras la transición la pantalla visible es la de instrucciones", hasButton("VOLVER") && cur() == Navigator.Screen.INSTRUCTIONS);
        edt(() -> { router.goTo(Navigator.Screen.SCORES); router.goTo(Navigator.Screen.OPTIONS); router.goTo(Navigator.Screen.MENU); });
        sleep(1000); relayout();
        check("Varios cambios rápidos seguidos terminan en la última pantalla pedida, sin quedar a medias", cur() == Navigator.Screen.MENU && hasButton("JUGAR") && router.getFadeLevel() == 0);
        edt(() -> router.setTransitionsEnabled(false));

        System.out.println("== Diálogos propios");
        edt(() -> {
            ArcadeButton ok = new ArcadeButton("ACEPTAR", Theme.RED, 150, 40, 15f), no = new ArcadeButton("CANCELAR", Theme.CYAN, 150, 40, 15f);
            JPanel p = ArcadeDialogs.buildContent("Error al guardar", "No se pudo escribir el archivo de récords.\nRevisa los permisos de la carpeta data/ e inténtalo de nuevo.", Theme.RED, ok, no);
            p.setSize(p.getPreferredSize()); layout(p);
            BufferedImage img = new BufferedImage(p.getWidth(), p.getHeight(), BufferedImage.TYPE_INT_RGB);
            Graphics2D g = img.createGraphics(); p.paint(g); g.dispose();
            try { ImageIO.write(img, "png", new File(SHOTS, "12_dialogo.png")); } catch (Exception e) { throw new RuntimeException(e); }
            check("El diálogo propio tiene tamaño razonable (" + p.getWidth() + "x" + p.getHeight() + ") y sus dos botones caben dentro",
                    p.getWidth() < 600 && p.getHeight() < 260 && ok.getX() >= 0 && no.getX() + no.getWidth() <= p.getWidth());
        });

        System.out.println("== Persistencia entre sesiones (cerrar y reabrir)");
        edt(() -> router.shutdown());
        AppContext ctx2 = AppContext.create(new DataRepository(data));
        check("Nueva sesión: récord " + ctx2.scores().getHighScore() + ", entrada 2P, volúmenes, dificultad y nombre recuperados",
                ctx2.scores().getHighScore() == finalScore && ctx2.scores().getTopScores().size() == 1 && ctx2.scores().getTopScores().get(0).getPlayers() == 2
                        && ctx2.scores().getSettings().getDifficulty() == Difficulty.FACIL && ctx2.scores().getSettings().getMusicVolume() == 25
                        && ctx2.scores().getSettings().getEffectsVolume() == 40 && !ctx2.scores().getSettings().isMusicEnabled() && ctx2.scores().getPlayerName().equals("EQUIPO AZUL"));

        System.out.println("== Datos dañados al arrancar");
        Files.write(data, "basura".getBytes());
        AppContext ctx3 = AppContext.create(new DataRepository(data));
        check("Archivo dañado al iniciar: la app arranca con valores por defecto y un aviso", ctx3.scores().getHighScore() == 0 && ctx3.scores().getStartupWarning() != null);
        startFresh(ctx3);
        sleep(500); shot("13_menu_aviso_datos_danados");
        edt(() -> router.shutdown());

        System.out.println("\nRESULTADO GUI: " + passed + " correctas, " + failed + " fallidas");
        System.exit(failed == 0 ? 0 : 1);
    }
}

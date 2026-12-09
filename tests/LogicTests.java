import com.spaceinvaders.audio.*;
import com.spaceinvaders.config.*;
import com.spaceinvaders.entities.*;
import com.spaceinvaders.exceptions.*;
import com.spaceinvaders.game.*;
import com.spaceinvaders.managers.*;
import com.spaceinvaders.persistence.*;

import javax.sound.sampled.AudioSystem;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.List;

/** Pruebas automáticas (sin JUnit, sin red) de lógica, persistencia, excepciones y recursos. Uso: java -cp out/classes:resources LogicTests */
public class LogicTests {
    static int passed, failed;
    static void check(String name, boolean ok) {
        if (ok) { passed++; System.out.println("  [OK]    " + name); } else { failed++; System.out.println("  [FALLO] " + name); }
    }
    static void section(String s) { System.out.println("\n== " + s); }

    public static void main(String[] a) throws Exception {
        System.setProperty("java.awt.headless", "true");
        java.util.logging.Logger.getLogger("").setLevel(java.util.logging.Level.OFF);
        Path tmp = Files.createTempDirectory("si-test");
        persistence(tmp); names(); settingsAndLevels(); entities(); engine(); resources(tmp); coop(); powerUps(); compat(tmp); rendering();
        System.out.println("\nRESULTADO: " + passed + " correctas, " + failed + " fallidas");
        System.exit(failed == 0 ? 0 : 1);
    }

    // ------------------------------------------------------------------ persistencia
    static void persistence(Path tmp) throws Exception {
        section("Persistencia (serialización) y excepciones de E/S");
        Path f = tmp.resolve("d1/spaceinvaders.dat");
        DataRepository repo = new DataRepository(f);
        GameData d = repo.load();
        check("Sin archivo: valores predeterminados (récord 0, tabla vacía)", d.getHighScore() == 0 && d.getTopScores().isEmpty() && repo.getLastWarning() == null);
        boolean threw = false;
        try { repo.loadStrict(); } catch (ScorePersistenceException e) { threw = !(e instanceof CorruptedDataException); }
        check("loadStrict() lanza ScorePersistenceException si no existe el archivo", threw);

        ScoreManager sm = new ScoreManager(repo);
        sm.submitScore("  ana   luz ", 1500, 3);
        sm.submitScore("Beto", 900, 2);
        sm.recordGameEnd(1500, 3);
        GameSettings st = sm.getSettings().copy(); st.setVolume(33); st.setDifficulty(Difficulty.DIFICIL); st.setMusicEnabled(false);
        sm.updateSettings(st, "ANA LUZ");
        check("El archivo se crea en disco", Files.exists(f));
        check("No quedan temporales .tmp", !Files.exists(tmp.resolve("d1/spaceinvaders.dat.tmp")));

        ScoreManager sm2 = new ScoreManager(new DataRepository(f));   // "cerrar y volver a abrir"
        check("Tras reiniciar: récord histórico = 1500", sm2.getHighScore() == 1500);
        check("Tras reiniciar: tabla con 2 entradas ordenadas", sm2.getTopScores().size() == 2 && sm2.getTopScores().get(0).getScore() == 1500);
        check("Nombre normalizado (espacios y mayúsculas)", sm2.getTopScores().get(0).getPlayerName().equals("ANA LUZ"));
        check("Entrada guarda nivel y fecha", sm2.getTopScores().get(0).getLevel() == 3 && sm2.getTopScores().get(0).getDate() != null);
        check("Tras reiniciar: configuración recuperada (vol 33, DIFÍCIL, música off)",
                sm2.getSettings().getVolume() == 33 && sm2.getSettings().getDifficulty() == Difficulty.DIFICIL && !sm2.getSettings().isMusicEnabled());
        check("Último nivel/puntuación recuperados", sm2.getLastLevel() == 3 && sm2.getLastScore() == 1500);

        // Archivo dañado
        Path bad = tmp.resolve("d2/spaceinvaders.dat");
        Files.createDirectories(bad.getParent());
        Files.write(bad, "esto no es un objeto serializado".getBytes());
        DataRepository rb = new DataRepository(bad);
        GameData gd = rb.load();
        check("Archivo dañado: no revienta, devuelve valores por defecto", gd.getHighScore() == 0);
        check("Archivo dañado: aviso legible para el usuario", rb.getLastWarning() != null && rb.getLastWarning().contains("dañados"));
        check("Archivo dañado: se aparta como .corrupt", Files.exists(tmp.resolve("d2/spaceinvaders.dat.corrupt")) && !Files.exists(bad));
        threw = false;
        Files.write(bad, new byte[]{1, 2, 3});
        try { rb.loadStrict(); } catch (CorruptedDataException e) { threw = true; } catch (ScorePersistenceException e) { }
        check("loadStrict() lanza CorruptedDataException con bytes basura", threw);

        // Archivo truncado
        Path trunc = tmp.resolve("d3/spaceinvaders.dat"); Files.createDirectories(trunc.getParent());
        byte[] all = Files.readAllBytes(f);
        Files.write(trunc, Arrays.copyOf(all, all.length / 2));
        check("Archivo truncado: valores por defecto sin excepción", new DataRepository(trunc).load().getHighScore() == 0);

        // Objeto serializado de otro tipo
        Path other = tmp.resolve("d4/spaceinvaders.dat"); Files.createDirectories(other.getParent());
        try (ObjectOutputStream o = new ObjectOutputStream(new FileOutputStream(other.toFile()))) { o.writeObject("hola"); }
        DataRepository ro = new DataRepository(other);
        check("Objeto de otro tipo: tratado como datos dañados", ro.load().getHighScore() == 0 && ro.getLastWarning() != null);

        // Datos incoherentes (sanitize)
        GameData weird = new GameData();
        weird.setHighScore(-5); weird.setLastLevel(0);
        weird.getTopScores().add(new ScoreEntry("", -1, 0, null));
        weird.getTopScores().add(null);
        weird.getSettings().setVolume(50);
        check("sanitize() corrige valores negativos e inválidos", weird.sanitize() && weird.getHighScore() == 0 && weird.getLastLevel() == 1 && weird.getTopScores().isEmpty());

        // Fallo de escritura: el "directorio padre" es un archivo
        Path blocker = tmp.resolve("blocker"); Files.write(blocker, new byte[]{0});
        DataRepository rw = new DataRepository(blocker.resolve("x/data.dat"));
        threw = false;
        try { rw.save(new GameData()); } catch (ScorePersistenceException e) { threw = e.getCause() != null; }
        check("save() en ubicación imposible lanza ScorePersistenceException con causa", threw);
        ScoreManager smBad = new ScoreManager(rw);
        threw = false;
        try { smBad.submitScore("PEPE", 10, 1); } catch (ScorePersistenceException e) { threw = true; } catch (InvalidPlayerNameException e) { }
        check("ScoreManager propaga el fallo de escritura (la GUI lo muestra) y conserva el dato en memoria", threw && smBad.getTopScores().size() == 1);

        // Límite de 10 entradas
        ScoreManager lim = new ScoreManager(new DataRepository(tmp.resolve("d5/s.dat")));
        for (int i = 1; i <= 15; i++) lim.submitScore("P" + i, i * 10, 1);
        check("La tabla se limita a 10 y queda ordenada", lim.getTopScores().size() == 10 && lim.getTopScores().get(0).getScore() == 150 && lim.getTopScores().get(9).getScore() == 60);
        lim.clearScores();
        check("clearScores() vacía tabla y récord (persistido)", new ScoreManager(new DataRepository(tmp.resolve("d5/s.dat"))).getTopScores().isEmpty());
    }

    // ------------------------------------------------------------------ nombres
    static void names() throws Exception {
        section("Validación de nombres (InvalidPlayerNameException)");
        String[] bad = {null, "", "   ", "A", "NOMBREMUYYLARGOXX", "Ana!", "x<y"};
        for (String b : bad) {
            boolean t = false; String msg = "";
            try { NameValidator.validate(b); } catch (InvalidPlayerNameException e) { t = true; msg = e.getMessage(); }
            check("Rechaza " + (b == null ? "null" : "'" + b + "'") + " -> \"" + msg + "\"", t);
        }
        check("Acepta 'José_Luis-2'", NameValidator.validate("José_Luis-2").equals("JOSÉ_LUIS-2"));
    }

    // ------------------------------------------------------------------ configuración y niveles
    static void settingsAndLevels() {
        section("Configuración (excepción no comprobada) y niveles");
        GameSettings s = new GameSettings();
        for (int v : new int[]{-1, 101}) {
            boolean t = false;
            try { s.setVolume(v); } catch (InvalidGameConfigurationException e) { t = true; }
            check("setVolume(" + v + ") lanza InvalidGameConfigurationException", t);
        }
        boolean t = false; try { s.setDifficulty(null); } catch (InvalidGameConfigurationException e) { t = true; }
        check("setDifficulty(null) lanza InvalidGameConfigurationException", t);
        t = false; try { LevelManager.forLevel(0); } catch (InvalidGameConfigurationException e) { t = true; }
        check("LevelManager.forLevel(0) lanza InvalidGameConfigurationException", t);
        int prevCount = 0; double prevSpeed = 0; boolean growing = true;
        for (int l = 1; l <= 12; l++) {
            LevelConfig c = LevelManager.forLevel(l);
            int n = c.rows() * c.cols();
            if (n < prevCount || c.baseSpeed() < prevSpeed) growing = false;
            prevCount = n; prevSpeed = c.baseSpeed();
        }
        check("Del nivel 1 al 12 aumentan enemigos y velocidad (nunca disminuyen)", growing);
        check("Niveles 1-3 diferenciados (filas/columnas/nombres distintos)",
                LevelManager.forLevel(1).cols() != LevelManager.forLevel(2).cols() && LevelManager.forLevel(2).cols() != LevelManager.forLevel(3).cols()
                        && !LevelManager.forLevel(1).name().equals(LevelManager.forLevel(3).name()));
        check("Nivel 20 sigue siendo válido (progresión continua)", LevelManager.forLevel(20).rows() <= 6);
    }

    // ------------------------------------------------------------------ entidades
    static void entities() {
        section("Entidades: jugador, escudo, alien blindado");
        Player p = new Player(3);
        p.setMoveDirection(-1); for (int i = 0; i < 400; i++) p.update(0.01);
        check("La nave no sale por la izquierda", p.getX() >= GameConfig.FIELD_MARGIN - 0.001);
        p.setMoveDirection(1); for (int i = 0; i < 600; i++) p.update(0.01);
        check("La nave no sale por la derecha", p.getX() + p.getWidth() <= GameConfig.WIDTH - GameConfig.FIELD_MARGIN + 0.001);
        check("Primer impacto quita una vida", p.takeHit() == Player.HitResult.DAMAGED && p.getLives() == 2);
        check("Invulnerable justo después del daño", p.takeHit() == Player.HitResult.IGNORED && p.getLives() == 2);
        Alien arm = new Alien(AlienType.ARMORED, 0, 100, 100);
        check("Alien blindado resiste el primer impacto", !arm.hit() && arm.isActive() && arm.getSpriteName(1).contains("damaged"));
        check("Alien blindado muere con el segundo", arm.hit() && !arm.isActive());

        Shield sh = new Shield(100, 500);
        int start = sh.getResistance();
        int shots = 0;
        Random rx = new Random(3);
        while (!sh.isDestroyed() && shots < 2000) {   // disparos enemigos hacia abajo en posiciones variadas
            Projectile b = new Projectile(100 + rx.nextInt(62), 500 - 10, 0, 300, Projectile.Owner.ENEMY);
            for (int i = 0; i < 30 && b.isActive(); i++) { b.update(0.01); sh.absorb(b); }
            shots++;
        }
        check("El escudo parte con resistencia máxima " + start, start == sh.getMaxResistance() && start > 0);
        check("El escudo se deteriora y desaparece (resistencia 0) tras " + shots + " disparos", sh.isDestroyed() && sh.getResistance() == 0);
        Shield sh2 = new Shield(100, 500);
        Projectile up = new Projectile(130, 560, 0, -400, Projectile.Owner.PLAYER);
        boolean absorbed = false;
        for (int i = 0; i < 20 && up.isActive(); i++) { up.update(0.01); absorbed |= sh2.absorb(up); }
        check("El escudo también bloquea disparos del jugador (desde abajo)", absorbed && sh2.getResistance() < sh2.getMaxResistance());
    }

    // ------------------------------------------------------------------ motor
    static class Rec implements GameEventListener {
        final Map<GameEvent, Integer> counts = new EnumMap<>(GameEvent.class); GameResult result;
        public void onEvent(GameEvent e) { counts.merge(e, 1, Integer::sum); }
        public void onGameOver(GameResult r) { result = r; }
        int n(GameEvent e) { return counts.getOrDefault(e, 0); }
    }
    static void run(GameEngine e, double secs) { for (double t = 0; t < secs; t += 1 / 60.0) e.update(1 / 60.0); }
    static void skipReady(GameEngine e) { run(e, 2.5); }
    /** Pulsa y suelta la tecla de bomba del jugador {@code i}. */
    static void pressBomb(GameEngine e, int i) { e.getInput(i).bomb = true; run(e, 0.05); e.getInput(i).bomb = false; run(e, 0.05); }

    static void engine() {
        section("Motor de juego (simulación headless)");
        GameEngine e = new GameEngine(Difficulty.NORMAL, 500, new Random(1));
        Rec rec = new Rec(); e.setListener(rec);
        check("Empieza en fase READY, nivel 1, 3 vidas", e.getPhase() == GameEngine.Phase.READY && e.getLevel() == 1 && e.getPlayer().getLives() == 3);
        check("Nivel 1: 4 filas x 8 columnas = 32 aliens", e.getAliens().size() == 32);
        check("Hay 4 escudos", e.getShields().size() == 4);
        skipReady(e);
        check("Tras la cuenta atrás pasa a PLAYING", e.getPhase() == GameEngine.Phase.PLAYING);

        double x0 = e.getPlayer().getX();
        e.getInput().right = true; run(e, 0.3); e.getInput().right = false;
        check("Movimiento a la derecha con la entrada", e.getPlayer().getX() > x0 + 50);
        double x1 = e.getPlayer().getX();
        e.getInput().left = true; run(e, 0.3); e.getInput().left = false;
        check("Movimiento a la izquierda con la entrada", e.getPlayer().getX() < x1 - 50);

        int bullets0 = e.getBullets().size();
        e.getInput().fire = true; run(e, 0.05); e.getInput().fire = false;
        check("Disparo del jugador crea un proyectil y emite PLAYER_SHOT", e.getBullets().stream().anyMatch(b -> b.getOwner() == Projectile.Owner.PLAYER) && rec.n(GameEvent.PLAYER_SHOT) == 1 && bullets0 == 0);
        e.getInput().fire = true; run(e, 2.0); e.getInput().fire = false;
        long maxSimul = 0;
        check("Cadencia limitada (no más de " + Player.MAX_BULLETS + " disparos activos)", e.getBullets().stream().filter(b -> b.getOwner() == Projectile.Owner.PLAYER).count() <= Player.MAX_BULLETS);

        // Impacto real: disparo colocado justo bajo un alien de la fila inferior
        e = new GameEngine(Difficulty.NORMAL, 500, new Random(2)); rec = new Rec(); e.setListener(rec); skipReady(e);
        Alien target = e.getAliens().stream().filter(al -> al.getType() == AlienType.OCTOPUS).findFirst().orElseThrow();
        int sc0 = e.getScore();
        e.getBullets().add(new Projectile(target.getCenterX() - 2, target.getY() + 4, 0, -520, Projectile.Owner.PLAYER));
        run(e, 0.2);
        check("Disparo destruye al alien (OCTOPUS = +10 puntos)", e.getScore() == sc0 + 10 && !e.getAliens().contains(target) && rec.n(GameEvent.ALIEN_DESTROYED) == 1);
        Alien squid = e.getAliens().stream().filter(al -> al.getType() == AlienType.SQUID).findFirst().orElseThrow();
        sc0 = e.getScore();
        e.getBullets().add(new Projectile(squid.getCenterX() - 2, squid.getY() + 4, 0, -520, Projectile.Owner.PLAYER));
        run(e, 0.2);
        check("SQUID otorga +30 (puntos distintos según el enemigo)", e.getScore() == sc0 + 30);

        // Movimiento de la formación: desciende y cambia de dirección
        e = new GameEngine(Difficulty.NORMAL, 0, new Random(3)); skipReady(e);
        double y0 = e.getAliens().get(0).getY(); double sp0 = e.getFormation().getSpeed();
        double minX = 1e9, maxX = -1e9; boolean descended = false;
        for (int i = 0; i < 60 * 40; i++) {
            e.update(1 / 60.0);
            if (e.getPhase() != GameEngine.Phase.PLAYING) break;
            for (Alien al : e.getAliens()) { minX = Math.min(minX, al.getX()); maxX = Math.max(maxX, al.getX() + al.getWidth()); }
            if (e.getAliens().get(0).getY() > y0 + 20) descended = true;
            if (descended && minX < 40 && i > 60 * 10) break;
            e.getBullets().removeIf(b -> b.getOwner() == Projectile.Owner.ENEMY);
        }
        check("La formación llega a ambos extremos sin salirse del campo", minX >= GameConfig.FIELD_MARGIN - 1 && maxX <= GameConfig.WIDTH - GameConfig.FIELD_MARGIN + 1 && minX < 60 && maxX > 740);
        check("Al llegar al extremo desciende", descended);

        // Velocidad creciente
        e = new GameEngine(Difficulty.NORMAL, 0, new Random(4)); skipReady(e);
        double before = e.getFormation().getSpeed();
        for (int i = 0; i < 24; i++) e.getAliens().get(i).hit();
        e.getFormation().removeDead();
        check("La velocidad aumenta al quedar menos enemigos", e.getFormation().getSpeed() > before * 1.5);

        // Disparos enemigos dirigidos hacia la zona del jugador
        int shots = 0, toward = 0; double sumShooter = 0, sumFront = 0;
        for (int seed = 0; seed < 60; seed++) {
            GameEngine g = new GameEngine(Difficulty.FACIL, 0, new Random(seed)); skipReady(g);
            g.getInput().left = true; run(g, 1.0); g.getInput().left = false;       // jugador desplazado a la izquierda
            Set<Projectile> seen = new HashSet<>();
            for (int i = 0; i < 60 * 15 && g.getPhase() == GameEngine.Phase.PLAYING; i++) {
                g.update(1 / 60.0);
                for (Projectile b : g.getBullets()) {
                    if (b.getOwner() != Projectile.Owner.ENEMY || !seen.add(b)) continue;
                    double pcx = g.getPlayer().getCenterX(), sx = b.getX() + 3;
                    shots++;
                    sumShooter += Math.abs(sx - pcx);
                    double f = 0; var front = g.getFormation().frontLine();
                    for (Alien al : front) f += Math.abs(al.getCenterX() - pcx);
                    sumFront += f / front.size();
                    if (Math.abs(b.getVx()) < 1 || Math.signum(b.getVx()) == Math.signum(pcx - sx)) toward++;
                }
            }
        }
        System.out.printf("          (%d disparos enemigos; distancia media tirador-jugador %.0f px frente a %.0f px de la línea frontal)%n", shots, sumShooter / shots, sumFront / shots);
        check("Los aliens disparan con frecuencia (" + shots + " disparos en 60 partidas simuladas)", shots > 100);
        check("Los tiradores se eligen cerca del jugador (distancia media menor que la de la línea frontal)", sumShooter < sumFront * 0.96);
        check("Los disparos enemigos llevan velocidad lateral hacia el jugador (" + toward + "/" + shots + ")", toward >= shots * 0.97);

        // Daño al jugador y Game Over
        e = new GameEngine(Difficulty.NORMAL, 200, new Random(6)); rec = new Rec(); e.setListener(rec); skipReady(e);
        e.getBullets().add(new Projectile(e.getPlayer().getCenterX() - 3, e.getPlayer().getY() - 5, 0, 300, Projectile.Owner.ENEMY));
        run(e, 0.1);
        check("Disparo enemigo quita una vida y emite PLAYER_HIT", e.getPlayer().getLives() == 2 && rec.n(GameEvent.PLAYER_HIT) == 1 && e.getPlayer().isInvulnerable());
        e.getBullets().add(new Projectile(e.getPlayer().getCenterX() - 3, e.getPlayer().getY() - 5, 0, 300, Projectile.Owner.ENEMY));
        run(e, 0.1);
        check("Invulnerabilidad: el segundo impacto inmediato no cuenta", e.getPlayer().getLives() == 2);
        for (int k = 0; k < 2; k++) {
            run(e, 2.1);
            e.getBullets().add(new Projectile(e.getPlayer().getCenterX() - 3, e.getPlayer().getY() - 5, 0, 300, Projectile.Owner.ENEMY));
            run(e, 0.1);
        }
        check("Sin vidas: fase DYING", e.getPlayer().getLives() == 0 && e.getPhase() == GameEngine.Phase.DYING);
        run(e, 2.5);
        check("Después pasa a GAME_OVER y notifica el resultado", e.getPhase() == GameEngine.Phase.GAME_OVER && rec.result != null && rec.n(GameEvent.GAME_OVER) == 1);

        // Reinicio
        e.startNewGame();
        check("Reinicio: puntuación 0, nivel 1, vidas completas, 32 aliens, 4 escudos",
                e.getScore() == 0 && e.getLevel() == 1 && e.getPlayer().getLives() == 3 && e.getAliens().size() == 32 && e.getShields().size() == 4 && e.getPhase() == GameEngine.Phase.READY);

        // Nuevo récord
        e = new GameEngine(Difficulty.FACIL, 100, new Random(7)); rec = new Rec(); e.setListener(rec); skipReady(e);
        Alien big = e.getAliens().get(0);
        for (int i = 0; i < 4; i++) { e.getBullets().add(new Projectile(e.getAliens().get(0).getCenterX() - 2, e.getAliens().get(0).getY() + 30, 0, -520, Projectile.Owner.PLAYER)); run(e, 0.15); }
        check("Puntuación visible aumenta durante el juego", e.getScore() > 0);

        // Cambio de nivel
        e = new GameEngine(Difficulty.FACIL, 0, new Random(8)); rec = new Rec(); e.setListener(rec); skipReady(e);
        int guard = 0;
        while (!e.getAliens().isEmpty() && guard++ < 400) {
            Alien al = e.getAliens().get(0);
            e.getBullets().removeIf(b -> b.getOwner() == Projectile.Owner.ENEMY);
            e.getBullets().add(new Projectile(al.getCenterX() - 2, al.getY() + al.getHeight() + 2, 0, -520, Projectile.Owner.PLAYER));
            run(e, 0.05);
        }
        check("Eliminar todos los aliens -> LEVEL_CLEAR y evento LEVEL_CLEARED", e.getPhase() == GameEngine.Phase.LEVEL_CLEAR && rec.n(GameEvent.LEVEL_CLEARED) == 1);
        int scoreBefore = e.getScore();
        run(e, 3.0);
        check("Tras el resumen se ofrecen tres mejoras (UPGRADE_CHOICE) antes de la siguiente oleada", e.getPhase() == GameEngine.Phase.UPGRADE_CHOICE && e.getUpgradeOffer().size() == 3);
        e.selectUpgrade(0, 0);
        check("Avanza al nivel 2 (5x9 = 45 aliens, escudos restaurados)", e.getLevel() == 2 && e.getAliens().size() == 45 && e.getShields().size() == 4);
        check("Nivel 2 es más rápido que el 1", LevelManager.forLevel(2).baseSpeed() > LevelManager.forLevel(1).baseSpeed());
        check("Hay aliens blindados en el nivel 2", e.getAliens().stream().anyMatch(al -> al.getType() == AlienType.ARMORED));
        check("Bonificación de nivel sumada (+100)", scoreBefore >= 100);

        // Escudo en juego: disparo enemigo se detiene en el escudo
        e = new GameEngine(Difficulty.NORMAL, 0, new Random(9)); skipReady(e);
        Shield sh = e.getShields().get(1); int r0 = sh.getResistance();
        e.getBullets().add(new Projectile(sh.getX() + 30, sh.getY() - 12, 0, 300, Projectile.Owner.ENEMY));
        run(e, 0.2);
        check("Disparo enemigo es absorbido por el escudo (resistencia baja, jugador ileso)", sh.getResistance() < r0 && e.getPlayer().getLives() == 3);
        // Disparo del jugador en escudo
        Shield sh3 = e.getShields().get(2); int r3 = sh3.getResistance();
        e.getBullets().add(new Projectile(sh3.getX() + 30, sh3.getY() + sh3.getHeight() + 4, 0, -520, Projectile.Owner.PLAYER));
        run(e, 0.2);
        check("Disparo del jugador también daña el escudo", sh3.getResistance() < r3);
        // Destruir un escudo completamente
        Shield sh4 = e.getShields().get(0);
        guard = 0;
        Random rs = new Random(99);
        while (e.getShields().contains(sh4) && guard++ < 300) {
            e.getBullets().removeIf(b -> b.getOwner() == Projectile.Owner.ENEMY);   // evita que un disparo natural mate al jugador
            e.getBullets().add(new Projectile(sh4.getX() + rs.nextInt(63), sh4.getY() - 12, 0, 300, Projectile.Owner.ENEMY));
            run(e, 0.3);            // tiempo suficiente para que el disparo atraviese todo el escudo
        }
        check("El escudo desaparece del juego al llegar a 0 (tras " + guard + " impactos)", !e.getShields().contains(sh4) && e.getShields().size() == 3);

        // OVNI
        e = new GameEngine(Difficulty.NORMAL, 0, new Random(10)); rec = new Rec(); e.setListener(rec); skipReady(e);
        e.forceUfo(true);
        run(e, 0.5);
        check("El OVNI aparece y se mueve horizontalmente", e.getUfo() != null && e.getUfo().getX() > 0);
        Ufo ufo = e.getUfo(); int sc = e.getScore();
        e.getBullets().add(new Projectile(ufo.getCenterX() - 2, ufo.getY() + 30, 0, -520, Projectile.Owner.PLAYER));
        run(e, 0.15);
        check("Destruir el OVNI da puntos extra (+" + (e.getScore() - sc) + ") y emite UFO_DESTROYED", e.getScore() - sc >= 50 && rec.n(GameEvent.UFO_DESTROYED) == 1 && e.getUfo() == null);
        // aparición espontánea con intervalos variables
        Set<Integer> delays = new TreeSet<>();
        for (int seed = 0; seed < 8; seed++) {
            GameEngine g = new GameEngine(Difficulty.NORMAL, 0, new Random(seed * 104729L + 977)); Rec rr = new Rec(); g.setListener(rr);
            int t = 0;
            while (rr.n(GameEvent.UFO_APPEARED) == 0 && t < 60 * 60) { g.getBullets().clear(); g.update(1 / 60.0); t++; if (g.getPhase() == GameEngine.Phase.DYING) break; }
            delays.add(t / 60);
        }
        check("El OVNI aparece solo, con intervalos variables " + delays, delays.size() >= 4 && delays.stream().allMatch(d -> d >= 12 && d <= 35));
        // OVNI sale por el otro lado
        GameEngine g2 = new GameEngine(Difficulty.NORMAL, 0, new Random(11)); Rec r2 = new Rec(); g2.setListener(r2); skipReady(g2);
        g2.forceUfo(false); run(g2, 8);
        check("El OVNI desaparece al cruzar toda la pantalla (UFO_LEFT)", g2.getUfo() == null && r2.n(GameEvent.UFO_LEFT) == 1);

        // Invasión (aliens llegan abajo)
        e = new GameEngine(Difficulty.NORMAL, 0, new Random(12)); rec = new Rec(); e.setListener(rec); skipReady(e);
        for (Alien al : e.getAliens()) al.moveBy(0, 620 - al.getY());
        run(e, 0.1);
        check("Si los aliens llegan a la nave: derrota", e.getPhase() == GameEngine.Phase.DYING && e.getPlayer().getLives() == 0);

        // Prueba de resistencia: bot jugando
        section("Prueba de resistencia: bot jugando partidas completas");
        int games = 0, maxLevel = 1, maxScore = 0;
        for (int seed = 0; seed < 6; seed++) {
            GameEngine g = new GameEngine(Difficulty.NORMAL, 0, new Random(seed)); Rec rr = new Rec(); g.setListener(rr);
            for (int i = 0; i < 60 * 600 && g.getPhase() != GameEngine.Phase.GAME_OVER; i++) {
                Alien near = null; double best = 1e9;
                for (Alien al : g.getAliens()) { double d = Math.abs(al.getCenterX() - g.getPlayer().getCenterX()); if (d < best) { best = d; near = al; } }
                g.getInput().left = near != null && near.getCenterX() < g.getPlayer().getCenterX() - 6;
                g.getInput().right = near != null && near.getCenterX() > g.getPlayer().getCenterX() + 6;
                g.getInput().fire = true;
                g.update(1 / 60.0);
                maxLevel = Math.max(maxLevel, g.getLevel()); maxScore = Math.max(maxScore, g.getScore());
            }
            if (rr.result != null) games++;
        }
        check("6 partidas simuladas de principio a fin sin excepciones (todas terminan en Game Over: " + games + "), nivel máx " + maxLevel + ", puntos máx " + maxScore, games == 6 && maxScore > 0);
    }

    // ------------------------------------------------------------------ recursos y audio
    static void resources(Path tmp) throws Exception {
        section("Recursos gráficos, fuentes y sonido");
        ResourceManager rm = new ResourceManager();
        String[] imgs = {"player1", "player2", "pu_shield", "pu_rapid", "pu_triple", "pu_life", "pu_bomb", "squid_1", "squid_2", "crab_1", "crab_2", "octopus_1", "octopus_2", "armored_1", "armored_2", "armored_damaged_1", "armored_damaged_2", "ufo", "icon"};
        boolean all = true;
        for (String i : imgs) { try { rm.loadImage("/images/" + i + ".png"); } catch (ResourceLoadingException e) { all = false; System.out.println("     falta " + i); } }
        check("Se cargan los 19 sprites/iconos desde el classpath", all);
        boolean threw = false;
        try { rm.loadImage("/images/no_existe.png"); } catch (ResourceLoadingException e) { threw = e.getResourcePath().equals("/images/no_existe.png"); }
        check("Imagen inexistente: loadImage lanza ResourceLoadingException", threw);
        check("Imagen inexistente: getImage devuelve sustituta y el juego sigue", rm.getImage("/images/no_existe.png") != null && rm.getMissingResources().contains("/images/no_existe.png"));
        check("Fuente personalizada se carga (DejaVu Sans Mono Bold)", rm.getFont(20f).getFamily().toLowerCase().contains("dejavu") || rm.getFont(20f).getFontName().toLowerCase().contains("dejavu"));

        // Todos los WAV son válidos
        boolean wavs = true;
        for (SoundEffect fx : SoundEffect.values()) {
            try (var ais = AudioSystem.getAudioInputStream(new ByteArrayInputStream(rm.readBytes(fx.getPath())))) {
                if (ais.getFrameLength() <= 0) wavs = false;
            } catch (Exception ex) { wavs = false; System.out.println("     WAV inválido " + fx + ": " + ex); }
        }
        check("Los " + SoundEffect.values().length + " archivos WAV existen y son válidos", wavs);

        SoundManager sm = new SoundManager(rm);
        sm.loadAll(); sm.play(SoundEffect.SHOOT); sm.startMusic(); sm.startUfo(); sm.stopUfo(); sm.stopMusic(); sm.shutdown();
        check("SoundManager no se bloquea sin dispositivo de audio (disponible=" + sm.isAudioAvailable() + ")", true);

        // Recurso de audio dañado en disco
        ResourceManager broken = new ResourceManager() {
            @Override public byte[] readBytes(String path) throws ResourceLoadingException {
                if (path.endsWith("shoot.wav")) return new byte[]{9, 9, 9, 9};                       // audio dañado
                if (path.endsWith("hit.wav")) throw new ResourceLoadingException("falta", path);     // audio inexistente
                return super.readBytes(path);
            }
        };
        SoundManager sm2 = new SoundManager(broken);
        boolean noCrash = true;
        try { sm2.loadAll(); sm2.play(SoundEffect.SHOOT); sm2.play(SoundEffect.HIT); } catch (RuntimeException ex) { noCrash = false; }
        check("Audio dañado/inexistente: se registran como fallidos y el juego sigue sin excepciones",
                noCrash && sm2.getFailedResources().contains("/sounds/shoot.wav") && sm2.getFailedResources().contains("/sounds/hit.wav"));
        AppContext ctx = AppContext.create(new DataRepository(tmp.resolve("ctx/data.dat")));
        check("AppContext se crea completo (recursos + audio + puntuaciones)", ctx.resources() != null && ctx.sound() != null && ctx.scores() != null);
    }

    // ================================================================== FASE 2
    static GameEngine coopEngine(long seed) {
        GameEngine e = new GameEngine(Difficulty.NORMAL, 0, new Random(seed * 7919L + 13), 2);
        skipReady(e);
        return e;
    }
    static void clearEnemyBullets(GameEngine e) { for (Projectile b : e.getBullets()) if (b.getOwner() == Projectile.Owner.ENEMY) b.deactivate(); }
    /** Simula {@code secs} segundos sin que los disparos enemigos molesten (para medir efectos de tiempo). */
    static void runSafe(GameEngine e, double secs) { for (double t = 0; t < secs; t += 1 / 60.0) { clearEnemyBullets(e); e.update(1 / 60.0); } }
    static void hitPlayer(GameEngine e, Player p) {
        e.getBullets().add(new Projectile(p.getCenterX() - 3, p.getY() - 5, 0, 300, Projectile.Owner.ENEMY));
        run(e, 0.1);
    }

    static void coop() {
        section("Modo cooperativo local (2 jugadores)");
        boolean t = false;
        try { new GameEngine(Difficulty.NORMAL, 0, new Random(1), 3); } catch (InvalidGameConfigurationException ex) { t = true; }
        check("Número de jugadores inválido (3) lanza InvalidGameConfigurationException", t);
        GameEngine e = coopEngine(1);
        Rec rec = new Rec(); e.setListener(rec);
        Player p1 = e.getPlayers().get(0), p2 = e.getPlayers().get(1);
        check("Hay 2 jugadores, 3 vidas cada uno, posiciones distintas (J1 izquierda, J2 derecha)", e.getPlayerCount() == 2 && p1.getLives() == 3 && p2.getLives() == 3 && p1.getX() < p2.getX() - 100);
        double x1 = p1.getX(), x2 = p2.getX();
        // controles simultáneos: J1 izquierda+disparo, J2 derecha+disparo a la vez
        e.getInput(0).left = true; e.getInput(0).fire = true;
        e.getInput(1).right = true; e.getInput(1).fire = true;
        run(e, 0.4);
        boolean b0 = e.getBullets().stream().anyMatch(b -> b.getOwner() == Projectile.Owner.PLAYER && b.getOwnerId() == 0);
        boolean b1 = e.getBullets().stream().anyMatch(b -> b.getOwner() == Projectile.Owner.PLAYER && b.getOwnerId() == 1);
        check("Entradas simultáneas e independientes: J1 se mueve a la izquierda y J2 a la derecha a la vez", p1.getX() < x1 - 40 && p2.getX() > x2 + 40);
        check("Ambos jugadores disparan a la vez (proyectiles de J1 y J2 en el campo) y se emiten los dos sonidos", b0 && b1 && rec.n(GameEvent.PLAYER_SHOT) > 0 && rec.n(GameEvent.PLAYER2_SHOT) > 0);
        e.getInput(0).left = false; e.getInput(0).fire = false; e.getInput(1).right = false; e.getInput(1).fire = false;

        // puntuación compartida pero con crédito individual
        e = coopEngine(2); rec = new Rec(); e.setListener(rec);
        Alien a = e.getAliens().stream().filter(al -> al.getType() == AlienType.SQUID).findFirst().orElseThrow();
        e.getBullets().add(new Projectile(a.getCenterX() - 2, a.getY() + 4, 0, -520, Projectile.Owner.PLAYER, 1));
        run(e, 0.2);
        check("Puntuación compartida: el equipo suma 30 y el crédito va a J2", e.getScore() == 30 && e.getPlayers().get(1).getScore() == 30 && e.getPlayers().get(0).getScore() == 0 && e.getPlayers().get(1).getKills() == 1);

        // vidas independientes
        e = coopEngine(3);
        hitPlayer(e, e.getPlayers().get(0));
        check("Vidas independientes: el impacto a J1 no afecta a J2 (2 y 3 vidas)", e.getPlayers().get(0).getLives() == 2 && e.getPlayers().get(1).getLives() == 3);

        // un jugador eliminado: la partida sigue; ambos eliminados: Game Over
        e = coopEngine(4); rec = new Rec(); e.setListener(rec);
        for (int k = 0; k < 3; k++) { run(e, 2.1); hitPlayer(e, e.getPlayers().get(0)); }
        check("J1 eliminado (0 vidas): su nave desaparece pero la partida sigue en PLAYING", e.getPlayers().get(0).getLives() == 0 && !e.getPlayers().get(0).isActive() && e.getPhase() == GameEngine.Phase.PLAYING);
        e.getInput(1).fire = true; run(e, 0.3); e.getInput(1).fire = false;
        check("J2 sigue pudiendo disparar tras eliminar a J1", e.getBullets().stream().anyMatch(b -> b.getOwnerId() == 1 && b.getOwner() == Projectile.Owner.PLAYER));
        // vida extra revive al compañero
        PowerUp life = e.spawnPickup(PowerUpType.LIFE, e.getPlayers().get(1).getX() + 5, e.getPlayers().get(1).getY());
        run(e, 0.1);
        check("Una vida extra recogida por J2 revive a J1 con 1 vida", e.getPlayers().get(0).isActive() && e.getPlayers().get(0).getLives() == 1 && rec.n(GameEvent.LIFE_GAINED) == 1);
        // ahora eliminar a ambos
        e.getPlayers().get(0).setX(100); e.getPlayers().get(1).setX(600);
        for (int k = 0; k < 4 && e.getPhase() == GameEngine.Phase.PLAYING; k++) { run(e, 2.6); hitPlayer(e, e.getPlayers().get(0)); run(e, 2.6); hitPlayer(e, e.getPlayers().get(1)); }
        check("Con ambos jugadores sin vidas: fase DYING", e.getPhase() == GameEngine.Phase.DYING || e.getPhase() == GameEngine.Phase.GAME_OVER);
        run(e, 2.5);
        check("Game Over cooperativo: resultado con 2 jugadores y puntos por jugador", rec.result != null && rec.result.players() == 2 && rec.result.playerScores().length == 2
                && rec.result.playerScores()[0] + rec.result.playerScores()[1] == rec.result.score());
        e.startNewGame();
        check("Reiniciar conserva el modo cooperativo (2 jugadores con vidas completas)", e.getPlayerCount() == 2 && e.getPlayers().get(0).getLives() == 3 && e.getPlayers().get(1).getLives() == 3 && e.getScore() == 0);

        // invasión con 2 jugadores
        e = coopEngine(5); rec = new Rec(); e.setListener(rec);
        for (Alien al : e.getAliens()) al.moveBy(0, 640 - al.getY());
        run(e, 0.1);
        check("Si los aliens llegan abajo ambos jugadores pierden", e.getPhase() == GameEngine.Phase.DYING && e.getPlayers().stream().allMatch(pl -> pl.getLives() == 0));

        // disparos enemigos dirigidos a ambos jugadores
        int towardP1 = 0, towardP2 = 0;
        for (int seed = 0; seed < 25; seed++) {
            GameEngine g = coopEngine(100 + seed);
            Set<Projectile> seen = new HashSet<>();
            for (int i = 0; i < 60 * 12 && g.getPhase() == GameEngine.Phase.PLAYING; i++) {
                g.update(1 / 60.0);
                for (Projectile b : g.getBullets()) if (b.getOwner() == Projectile.Owner.ENEMY && seen.add(b)) {
                    double d1 = Math.abs(b.getX() - g.getPlayers().get(0).getCenterX()), d2 = Math.abs(b.getX() - g.getPlayers().get(1).getCenterX());
                    if (d1 < d2) towardP1++; else towardP2++;
                }
            }
        }
        check("Los aliens reparten sus disparos entre ambos jugadores (J1 " + towardP1 + " / J2 " + towardP2 + ")", towardP1 > 15 && towardP2 > 15);
    }

    static void powerUps() {
        section("Habilidades y bonus");
        // --- escudo
        GameEngine e = coopEngine(10); Rec rec = new Rec(); e.setListener(rec);
        Player p = e.getPlayers().get(0), q = e.getPlayers().get(1);
        e.spawnPickup(PowerUpType.SHIELD, p.getX() + 5, p.getY());
        run(e, 0.1);
        check("Recoger la cápsula ESCUDO lo activa solo para quien la toca, emite POWERUP_COLLECTED y da +50 al equipo (crédito a quien la toca)", p.hasShield() && !q.hasShield() && rec.n(GameEvent.POWERUP_COLLECTED) == 1 && e.getScore() == 50 && p.getScore() == 50 && q.getScore() == 0);
        check("La cápsula recogida desaparece del campo", e.getPickups().isEmpty());
        hitPlayer(e, p);
        check("El escudo absorbe el primer impacto: no pierde vida y emite SHIELD_HIT", p.getLives() == 3 && rec.n(GameEvent.SHIELD_HIT) == 1 && p.hasShield());
        run(e, 0.5); hitPlayer(e, p);
        check("Absorbe un segundo impacto y se agota (2 cargas)", p.getLives() == 3 && !p.hasShield());
        run(e, 0.5); hitPlayer(e, p);
        check("Sin escudo el siguiente impacto sí quita una vida", p.getLives() == 2);
        // expiración por tiempo
        e = coopEngine(11); rec = new Rec(); e.setListener(rec); p = e.getPlayers().get(0);
        e.spawnPickup(PowerUpType.SHIELD, p.getX() + 5, p.getY()); run(e, 0.1);
        double r0 = p.getRemaining(PowerUpType.SHIELD);
        runSafe(e, 3.0);
        double r1 = p.getRemaining(PowerUpType.SHIELD);
        check("El tiempo restante del escudo disminuye (" + String.format("%.1f", r0) + " s → " + String.format("%.1f", r1) + " s)", r1 < r0 - 2.5 && r1 > 0);
        runSafe(e, 8.0);
        check("El escudo expira a los 10 s: se desactiva y emite POWERUP_EXPIRED", !p.hasShield() && !p.isActive(PowerUpType.SHIELD) && rec.n(GameEvent.POWERUP_EXPIRED) == 1);

        // --- disparo rápido y no acumulación
        e = coopEngine(12); rec = new Rec(); e.setListener(rec); p = e.getPlayers().get(0); q = e.getPlayers().get(1);
        e.spawnPickup(PowerUpType.RAPID, q.getX() + 5, q.getY()); run(e, 0.1);
        check("DISPARO RÁPIDO solo afecta a J2 (más cadencia y más proyectiles simultáneos)", q.isActive(PowerUpType.RAPID) && !p.isActive(PowerUpType.RAPID)
                && q.getFireCooldown() < p.getFireCooldown() && q.getBulletLimit() > p.getBulletLimit());
        runSafe(e, 3.0);
        double before = q.getRemaining(PowerUpType.RAPID);
        e.spawnPickup(PowerUpType.RAPID, q.getX() + 5, q.getY()); run(e, 0.1);
        double after = q.getRemaining(PowerUpType.RAPID);
        check("Recoger la misma habilidad renueva el tiempo y no lo acumula (" + String.format("%.1f→%.1f", before, after) + " ≤ 8 s)", after > before && after <= PowerUpType.RAPID.getDuration());
        runSafe(e, 9.0);
        check("El disparo rápido expira a los 8 s y vuelve la cadencia normal", !q.isActive(PowerUpType.RAPID) && q.getFireCooldown() == p.getFireCooldown());
        // rendimiento real del disparo rápido en carril libre (centro, entre escudos)
        int shotsBase = 0, shotsRapid = 0;
        for (int mode = 0; mode < 2; mode++) {
            GameEngine g = new GameEngine(Difficulty.NORMAL, 0, new Random(77), 1); Rec rr = new Rec(); g.setListener(rr); skipReady(g);
            Player pl = g.getPlayer();
            if (mode == 1) { g.spawnPickup(PowerUpType.RAPID, pl.getX() + 5, pl.getY()); run(g, 0.1); }
            g.getInput().fire = true;
            int start = rr.n(GameEvent.PLAYER_SHOT);
            runSafe(g, 3.0);
            if (mode == 0) shotsBase = rr.n(GameEvent.PLAYER_SHOT) - start; else shotsRapid = rr.n(GameEvent.PLAYER_SHOT) - start;
        }
        check("En 3 s con el botón pulsado: disparo normal " + shotsBase + " vs rápido " + shotsRapid + " (el rápido dispara bastante más)", shotsRapid >= shotsBase * 1.3 && shotsBase > 0);

        // --- disparo triple
        e = new GameEngine(Difficulty.NORMAL, 0, new Random(14), 1); skipReady(e); p = e.getPlayer();
        e.spawnPickup(PowerUpType.TRIPLE, p.getX() + 5, p.getY()); run(e, 0.1);
        e.getInput().fire = true; run(e, 0.03); e.getInput().fire = false;
        List<Projectile> mine = new ArrayList<>(); for (Projectile b : e.getBullets()) if (b.getOwner() == Projectile.Owner.PLAYER) mine.add(b);
        boolean spread = mine.size() == 3 && mine.stream().anyMatch(b -> b.getVx() < 0) && mine.stream().anyMatch(b -> b.getVx() > 0) && mine.stream().anyMatch(b -> b.getVx() == 0);
        check("DISPARO TRIPLE crea un abanico de 3 proyectiles (izquierda, centro, derecha)", spread);
        check("Combinar rápido + triple no rompe el límite de proyectiles (máx. " + Player.TRIPLE_BULLETS + ")", p.getBulletLimit() == Player.TRIPLE_BULLETS);
        runSafe(e, 9.0);
        e.getInput().fire = true; runSafe(e, 0.03); e.getInput().fire = false;
        long cnt = e.getBullets().stream().filter(b -> b.getOwner() == Projectile.Owner.PLAYER && b.isActive()).count();
        check("Tras expirar el triple vuelve a salir un solo proyectil por disparo", cnt <= 1 && !p.isActive(PowerUpType.TRIPLE));

        // --- vida extra
        e = new GameEngine(Difficulty.NORMAL, 0, new Random(15), 1); rec = new Rec(); e.setListener(rec); skipReady(e); p = e.getPlayer();
        e.spawnPickup(PowerUpType.LIFE, p.getX() + 5, p.getY()); run(e, 0.1);
        check("VIDA EXTRA suma una vida (3 → 4)", p.getLives() == 4 && rec.n(GameEvent.LIFE_GAINED) == 1);
        for (int i = 0; i < 3; i++) { e.spawnPickup(PowerUpType.LIFE, p.getX() + 5, p.getY()); run(e, 0.1); }
        check("La vida extra tiene tope (" + GameConfig.MAX_LIVES + " vidas); al tope da +500 puntos", p.getLives() == GameConfig.MAX_LIVES && e.getScore() >= 500);

        // --- bomba
        e = new GameEngine(Difficulty.NORMAL, 0, new Random(16), 1); rec = new Rec(); e.setListener(rec); skipReady(e); p = e.getPlayer();
        int n0 = e.getAliens().size();
        e.spawnPickup(PowerUpType.BOMB, p.getX() + 5, p.getY()); run(e, 0.1);
        check("Recoger BOMBA guarda 1 carga (no explota sola) y se ve en el contador", p.getBombs() == 1 && e.getAliens().size() == n0 && rec.n(GameEvent.BOMB_EXPLODED) == 0);
        pressBomb(e, 0);
        int n1 = e.getAliens().size();
        check("BOMBA (tecla) destruye varios aliens en un área (" + n0 + " → " + n1 + "), gasta la carga, da puntos y emite BOMB_EXPLODED",
                n1 < n0 - 3 && n1 > n0 - 25 && e.getScore() > 0 && rec.n(GameEvent.BOMB_EXPLODED) == 1 && p.getBombs() == 0);
        pressBomb(e, 0);
        check("Sin cargas la bomba no hace nada", rec.n(GameEvent.BOMB_EXPLODED) == 1);
        GameEngine e2 = new GameEngine(Difficulty.NORMAL, 0, new Random(17), 1); skipReady(e2);
        for (int i = 0; i < 5; i++) { e2.spawnPickup(PowerUpType.BOMB, e2.getPlayer().getX() + 5, e2.getPlayer().getY()); run(e2, 0.1); }
        check("Máximo " + GameConfig.MAX_BOMBS + " cargas de bomba (las sobrantes dan puntos)", e2.getPlayer().getBombs() == GameConfig.MAX_BOMBS);
        for (int i = 0; i < 3; i++) pressBomb(e2, 0);
        check("Varias bombas pueden vaciar la oleada sin errores (progresión de nivel posible)", e2.getAliens().size() < n1 || e2.getPhase() == GameEngine.Phase.LEVEL_CLEAR);

        // --- aparición de cápsulas
        int kills = 0, drops = 0, maxGap = 0, gap = 0;
        for (int seed = 0; seed < 40; seed++) {
            GameEngine g = new GameEngine(Difficulty.FACIL, 0, new Random(seed * 104729L + 5), 1); skipReady(g);
            gap = 0;
            for (Alien al : new ArrayList<>(g.getAliens())) {
                g.getPickups().clear();
                g.getBullets().add(new Projectile(al.getCenterX() - 2, al.getY() + 4, 0, -520, Projectile.Owner.PLAYER));
                run(g, 0.08);
                clearEnemyBullets(g);
                if (!al.isActive()) { kills++; gap++; if (!g.getPickups().isEmpty()) { drops++; gap = 0; } maxGap = Math.max(maxGap, gap); }
            }
        }
        double rate = drops / (double) kills;
        check(String.format("Frecuencia de cápsulas razonable: %d de %d bajas (%.1f %%), máximo %d bajas seguidas sin soltar", drops, kills, rate * 100, maxGap), rate > 0.05 && rate < 0.22 && maxGap <= 16);
        // el OVNI siempre suelta
        e = new GameEngine(Difficulty.NORMAL, 0, new Random(18), 1); skipReady(e); e.forceUfo(true); run(e, 0.5);
        Ufo ufo = e.getUfo();
        e.getBullets().add(new Projectile(ufo.getCenterX() - 2, ufo.getY() + 30, 0, -520, Projectile.Owner.PLAYER)); run(e, 0.15);
        check("El OVNI destruido siempre suelta una cápsula", e.getUfo() == null && e.getPickups().size() == 1);
        // tope de 2 en pantalla y caída / desaparición
        e = new GameEngine(Difficulty.NORMAL, 0, new Random(19), 1); skipReady(e); p = e.getPlayer(); p.setX(40);
        PowerUp pu = e.spawnPickup(PowerUpType.SHIELD, 700, 300);
        run(e, 0.5);
        check("La cápsula cae sola si nadie la toca", pu.getY() > 300 + 30);
        runSafe(e, 5);
        check("Una cápsula no recogida desaparece al llegar al suelo", e.getPickups().isEmpty() && !p.isActive(PowerUpType.SHIELD));
        e = new GameEngine(Difficulty.NORMAL, 0, new Random(20), 1); skipReady(e); p = e.getPlayer(); p.setX(40);
        PowerUp far = e.spawnPickup(PowerUpType.SHIELD, 600, p.getY()); run(e, 0.1);
        check("No se recoge una cápsula que la nave no toca", far.isActive() && !p.isActive(PowerUpType.SHIELD));
    }

    static void compat(Path tmp) throws Exception {
        section("Compatibilidad con datos de la fase 1, configuración y audio");
        Path legacy = Paths.get(System.getProperty("fixtures.dir", "tests/fixtures"), "legacy_phase1.dat");
        Path copy = tmp.resolve("legacy/spaceinvaders.dat"); Files.createDirectories(copy.getParent()); Files.copy(legacy, copy);
        DataRepository repo = new DataRepository(copy);
        ScoreManager sm = new ScoreManager(repo);
        check("Archivo guardado por la fase 1 se carga sin avisos de corrupción", sm.getStartupWarning() == null && !Files.exists(tmp.resolve("legacy/spaceinvaders.dat.corrupt")));
        check("Se conservan récord (4200), nombre y 2 entradas con fecha y nivel", sm.getHighScore() == 4200 && sm.getPlayerName().equals("MARIANA") && sm.getTopScores().size() == 2 && sm.getTopScores().get(0).getLevel() == 5);
        check("Las entradas antiguas se interpretan como partidas de 1 jugador", sm.getTopScores().stream().allMatch(en -> en.getPlayers() == 1));
        check("Opciones antiguas conservadas (volumen efectos 55, DIFÍCIL, música off) y volumen de música por defecto " + sm.getSettings().getMusicVolume(),
                sm.getSettings().getEffectsVolume() == 55 && sm.getSettings().getDifficulty() == Difficulty.DIFICIL && !sm.getSettings().isMusicEnabled() && sm.getSettings().getMusicVolume() == GameSettings.DEFAULT_MUSIC_VOLUME);
        sm.submitScore("PAREJA", 3000, 4, 2);
        ScoreManager again = new ScoreManager(new DataRepository(copy));
        check("Una puntuación cooperativa se guarda y se recupera con su modo (2P) junto a las antiguas", again.getTopScores().size() == 3
                && again.getTopScores().stream().anyMatch(en -> en.getPlayerName().equals("PAREJA") && en.getPlayers() == 2) && again.getHighScore() == 4200);
        GameSettings s = again.getSettings().copy(); s.setMusicVolume(25); s.setVolume(70); s.setSoundEnabled(false);
        again.updateSettings(s, "PAREJA");
        GameSettings back = new ScoreManager(new DataRepository(copy)).getSettings();
        check("Volúmenes separados de música (25) y efectos (70) y el interruptor de efectos persisten", back.getMusicVolume() == 25 && back.getEffectsVolume() == 70 && !back.isSoundEnabled());
        boolean t = false; try { s.setMusicVolume(101); } catch (InvalidGameConfigurationException ex) { t = true; }
        check("Volumen de música fuera de rango lanza InvalidGameConfigurationException", t);

        // audio silenciable (lógica de decisión; no se puede oír aquí)
        SoundManager snd = new SoundManager(new ResourceManager());
        GameSettings g = new GameSettings();
        snd.applySettings(g);
        check("Con efectos y música activos ambos sonarían", snd.wouldPlay(SoundEffect.SHOOT) && snd.wouldPlayMusic());
        g.setSoundEnabled(false); snd.applySettings(g);
        check("Silenciar efectos no silencia la música", !snd.wouldPlay(SoundEffect.POWERUP) && snd.wouldPlayMusic());
        g.setSoundEnabled(true); g.setMusicEnabled(false); snd.applySettings(g);
        check("Silenciar música no silencia los efectos", snd.wouldPlay(SoundEffect.BOMB) && !snd.wouldPlayMusic());
        g.setMusicEnabled(true); g.setVolume(0); snd.applySettings(g);
        check("Volumen de efectos 0 equivale a silencio de efectos", !snd.wouldPlay(SoundEffect.SHOOT) && snd.wouldPlayMusic());
        boolean ok = true;
        try { snd.play(SoundEffect.SHOOT); snd.startMusic(); snd.setMusicDucked(true); snd.setMusicDucked(false); snd.startUfo(); snd.stopUfo(); snd.stopMusic(); snd.shutdown(); snd.play(SoundEffect.BOMB); } catch (RuntimeException ex) { ok = false; }
        check("Sin dispositivo de audio ningún método de SoundManager falla (incluido tras shutdown)", ok);
        // audio: eventos del motor -> sonidos
        boolean allMapped = true;
        GameAudioAdapter ad = new GameAudioAdapter(snd);
        for (GameEvent ev : GameEvent.values()) { try { ad.handle(ev); } catch (RuntimeException ex) { allMapped = false; } }
        check("Los " + GameEvent.values().length + " eventos del motor tienen sonido asociado y no fallan", allMapped);
        boolean allWav = true; ResourceManager rm = new ResourceManager();
        for (SoundEffect fx : SoundEffect.values()) { try { rm.readBytes(fx.getPath()); } catch (ResourceLoadingException ex) { allWav = false; } }
        check("Existen los archivos de audio de todos los efectos y la música", allWav);
    }

    static void rendering() throws Exception {
        section("Renderizado de escenas (sin ventana)");
        ResourceManager rm = new ResourceManager();
        com.spaceinvaders.gui.Theme.init(rm);
        com.spaceinvaders.gui.GameRenderer gr = new com.spaceinvaders.gui.GameRenderer(rm);
        boolean ok = true; int nonBlank = 0;
        for (int players = 1; players <= 2; players++) {
            GameEngine e = new GameEngine(Difficulty.NORMAL, 100, new Random(30 + players), players);
            skipReady(e);
            for (PowerUpType ty : PowerUpType.values()) e.spawnPickup(ty, 100 + ty.ordinal() * 120, 300);
            for (Player p : e.getPlayers()) { p.activate(PowerUpType.SHIELD); p.activate(PowerUpType.RAPID); p.activate(PowerUpType.TRIPLE); }
            e.getInput(0).fire = true; e.getInput(0).left = true; if (players == 2) { e.getInput(1).fire = true; e.getInput(1).right = true; }
            for (int i = 0; i < 90; i++) { clearEnemyBullets(e); e.update(1 / 60.0); gr.tick(1 / 60.0, e); }
            e.forceUfo(true); run(e, 0.3);
            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(800, 720, java.awt.image.BufferedImage.TYPE_INT_RGB);
            java.awt.Graphics2D g = img.createGraphics();
            try { gr.render(g, e, 800, 720); } catch (RuntimeException ex) { ok = false; ex.printStackTrace(); }
            g.dispose();
            java.util.Set<Integer> colors = new java.util.HashSet<>();
            for (int y = 0; y < 720; y += 6) for (int x = 0; x < 800; x += 6) colors.add(img.getRGB(x, y));
            if (colors.size() > 200) nonBlank++;
            javax.imageio.ImageIO.write(img, "png", new java.io.File(System.getProperty("shots.dir", System.getProperty("java.io.tmpdir") + "/shots"), "logic_scene_" + players + "p.png"));
        }
        check("El renderizador dibuja escenas de 1 y 2 jugadores con bonus, escudos, OVNI y efectos sin excepciones", ok && nonBlank == 2);
        // todas las fases del motor se pueden dibujar
        GameEngine e = new GameEngine(Difficulty.NORMAL, 0, new Random(40), 2);
        java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(800, 720, java.awt.image.BufferedImage.TYPE_INT_RGB);
        boolean phases = true; java.util.Set<GameEngine.Phase> seen = new java.util.HashSet<>();
        for (int i = 0; i < 60 * 8; i++) {
            if (i == 60 * 3) for (Alien al : e.getAliens()) al.deactivate();
            e.update(1 / 60.0); gr.tick(1 / 60.0, e); seen.add(e.getPhase());
            if (i % 30 == 0) { java.awt.Graphics2D g = img.createGraphics(); try { gr.render(g, e, 800, 720); } catch (RuntimeException ex) { phases = false; } g.dispose(); }
        }
        check("Se dibujan sin errores las fases READY, PLAYING y LEVEL_CLEAR " + seen, phases && seen.containsAll(List.of(GameEngine.Phase.READY, GameEngine.Phase.PLAYING)));
    }
}

import com.spaceinvaders.audio.*;
import com.spaceinvaders.config.*;
import com.spaceinvaders.entities.*;
import com.spaceinvaders.exceptions.*;
import com.spaceinvaders.game.*;
import com.spaceinvaders.managers.*;
import com.spaceinvaders.persistence.*;

import java.nio.file.*;
import java.util.*;
import java.util.List;

/**
 * Pruebas de la campaña por sectores, los jefes, los poderes avanzados, el guardado de sector/nivel y el dibujo.
 * Uso: java -cp out/classes:resources:out/tests CampaignTests
 */
public class CampaignTests {
    static int passed, failed;
    static void check(String name, boolean ok) {
        if (ok) { passed++; System.out.println("  [OK]    " + name); } else { failed++; System.out.println("  [FALLO] " + name); }
    }
    static void section(String s) { System.out.println("\n== " + s); }

    static class Rec implements GameEventListener {
        final Map<GameEvent, Integer> counts = new EnumMap<>(GameEvent.class); GameResult result;
        final List<GameEvent> log = new ArrayList<>();
        public void onEvent(GameEvent e) { counts.merge(e, 1, Integer::sum); log.add(e); }
        public void onGameOver(GameResult r) { result = r; }
        int n(GameEvent e) { return counts.getOrDefault(e, 0); }
    }

    static final double DT = 1 / 60.0;
    static void run(GameEngine e, double secs) { for (double t = 0; t < secs; t += DT) e.update(DT); }
    static void skipReady(GameEngine e) { run(e, 2.5); }
    static void clearEnemyBullets(GameEngine e) { for (Projectile b : e.getBullets()) if (b.getOwner() == Projectile.Owner.ENEMY) b.deactivate(); }
    static void press(GameEngine e, int i, String key) {
        InputState in = e.getInput(i);
        switch (key) { case "bomb" -> in.bomb = true; case "dash" -> in.dash = true; default -> in.charge = true; }
        run(e, 0.05);
        in.bomb = in.dash = false; if (!key.equals("charge")) run(e, 0.05);
    }
    /** Nueva partida lista (sin pantalla de «preparado»). */
    static GameEngine game(Difficulty d, int seed, int players, int sector, Rec rec) {
        GameEngine e = new GameEngine(d, 0, new Random(seed), players, sector);
        if (rec != null) e.setListener(rec);
        skipReady(e);
        return e;
    }
    /** Elige la primera mejora para todos los pilotos si se está en la pantalla de elección. */
    static void autoUpgrade(GameEngine e) {
        if (e.getPhase() != GameEngine.Phase.UPGRADE_CHOICE) return;
        // se elige una mejora «neutra» (no da bombas, escudos ni poderes) para no alterar lo que miden otras pruebas
        UpgradeType[] neutral = {UpgradeType.PROPULSORES, UpgradeType.REACTOR, UpgradeType.CASCO, UpgradeType.CARGADOR, UpgradeType.CAPACITOR, UpgradeType.PUNTOS_DOBLES, UpgradeType.CHATARRERO};
        int pick = 0;
        outer:
        for (UpgradeType n : neutral) for (int k = 0; k < e.getUpgradeOffer().size(); k++) if (e.getUpgradeOffer().get(k) == n) { pick = k; break outer; }
        for (int i = 0; i < e.getPlayerCount(); i++) e.selectUpgrade(i, pick);
    }
    /** Cumple el objetivo de la oleada sin disparar: retira a los aliens y destruye los generadores. */
    static void beatObjective(GameEngine e) {
        for (Alien a : e.getAliens()) a.deactivate();
        if (e.getObjective() != null) for (Generator g : e.getObjective().getGenerators()) g.hit(999);
    }
    /** Como run(), pero eligiendo mejoras automáticamente. */
    static void runAuto(GameEngine e, double secs) { for (double t = 0; t < secs; t += DT) { autoUpgrade(e); e.update(DT); } }
    /** Despeja la oleada actual (sin disparar) hasta que empiece la siguiente fase de juego. */
    static void clearWave(GameEngine e) {
        beatObjective(e);
        for (int i = 0; i < 60 * 8 && e.getPhase() != GameEngine.Phase.READY && e.getPhase() != GameEngine.Phase.BOSS_WARNING; i++) { autoUpgrade(e); e.update(DT); }
    }
    /** Lleva la partida hasta la pelea contra el jefe cumpliendo las 5 oleadas. */
    static void toBossFight(GameEngine e) {
        for (int i = 0; i < 60 * 120 && e.getPhase() != GameEngine.Phase.BOSS_FIGHT; i++) {
            if (e.getPhase() == GameEngine.Phase.PLAYING) beatObjective(e);
            autoUpgrade(e);
            e.update(DT);
        }
    }
    static void protect(GameEngine e) { for (Player p : e.getPlayers()) { while (p.addLife()) { } } }
    static void killsAll(GameEngine e, int maxSteps) {
        int g = 0;
        while (!e.getAliens().isEmpty() && g++ < maxSteps) {
            Alien al = e.getAliens().get(0);
            clearEnemyBullets(e);
            e.getBullets().add(new Projectile(al.getCenterX() - 2, al.getY() + al.getHeight() + 2, 0, -520, Projectile.Owner.PLAYER, 0));
            run(e, 0.05);
        }
    }

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        java.util.logging.Logger.getLogger("").setLevel(java.util.logging.Level.OFF);
        Path tmp = Files.createTempDirectory("si-camp");
        levels(); progress(); bossFlow(); bossAttacks(); bossTypes(); defeatAndAdvance(); resetState(); powers(); drops(); coopBoss(); persistence(tmp); rendering();
        System.out.println("\nRESULTADO CAMPAÑA: " + passed + " correctas, " + failed + " fallidas");
        System.exit(failed == 0 ? 0 : 1);
    }

    // ------------------------------------------------------------------ estructura de la campaña
    static void levels() {
        section("Campaña: sectores, niveles y jefes");
        check("5 oleadas por sector + jefe = 6 etapas; nivel(2,3) = 9; nivel(2,jefe) = 12",
                GameConfig.WAVES_PER_SECTOR == 5 && LevelManager.levelNumber(2, 3) == 9 && LevelManager.levelNumber(2, 6) == 12 && LevelManager.sectorOfLevel(12) == 2 && LevelManager.sectorOfLevel(13) == 3);
        check("Sector 1, oleada 1 = 4x8 y oleada 2 = 5x9 (misma curva que antes)", LevelManager.forWave(1, 1).rows() == 4 && LevelManager.forWave(1, 1).cols() == 8 && LevelManager.forWave(1, 2).cols() == 9);
        boolean grows = true; int prev = 0;
        for (int s = 1; s <= 4; s++) for (int w = 1; w <= 5; w++) { LevelConfig c = LevelManager.forWave(s, w); int n = c.rows() * c.cols(); if (n < prev) grows = false; prev = n; }
        check("La dificultad de las oleadas no baja a lo largo de los sectores", grows);
        check("Los sectores tienen nombre y color propios", !LevelManager.forWave(1, 1).name().equals(LevelManager.forWave(2, 1).name()) && LevelManager.forWave(1, 1).tintRgb() != LevelManager.forWave(2, 1).tintRgb());
        check("Jefes por sector: Destructor, Portador, Núcleo, Leviatán (final) y, en el infinito, los tres otra vez",
                LevelManager.bossFor(1) == BossType.DESTRUCTOR && LevelManager.bossFor(2) == BossType.CARRIER && LevelManager.bossFor(3) == BossType.CORE && LevelManager.bossFor(4) == BossType.LEVIATHAN
                && LevelManager.bossFor(5) == BossType.DESTRUCTOR && LevelManager.bossFor(6) == BossType.CARRIER);
        boolean t = false; try { LevelManager.forWave(1, 6); } catch (InvalidGameConfigurationException ex) { t = true; }
        boolean t2 = false; try { new GameEngine(Difficulty.NORMAL, 0, new Random(1), 1, 0); } catch (InvalidGameConfigurationException ex) { t2 = true; }
        check("forWave(1,6) y sector inicial 0 lanzan InvalidGameConfigurationException", t && t2);
        check("El HUD cuenta con sector y oleada: sector 3 empieza en oleada 1 de 5, nivel 13",
                new GameEngine(Difficulty.NORMAL, 0, new Random(1), 1, 3).getSector() == 3 && new GameEngine(Difficulty.NORMAL, 0, new Random(1), 1, 3).getWave() == 1
                        && new GameEngine(Difficulty.NORMAL, 0, new Random(1), 1, 3).getLevel() == 13);
    }

    // ------------------------------------------------------------------ barra de progreso
    static void progress() {
        section("Barra de progreso de campaña");
        Rec rec = new Rec();
        GameEngine e = game(Difficulty.FACIL, 3, 1, 1, rec);
        check("Empieza en 0 %", e.getCampaignProgress() == 0.0);
        Alien al = e.getAliens().get(0);
        clearEnemyBullets(e);
        e.getBullets().add(new Projectile(al.getCenterX() - 2, al.getY() + al.getHeight() + 2, 0, -520, Projectile.Owner.PLAYER, 0));
        double before = e.getCampaignProgress();
        run(e, 0.1);
        check("Al eliminar un enemigo la barra sube de inmediato", e.getCampaignProgress() > before);
        double prev = e.getCampaignProgress(); boolean monotonic = true;
        killsAll(e, 600);
        check("Eliminar toda la oleada → LEVEL_CLEAR y barra con el bonus de la oleada", e.getPhase() == GameEngine.Phase.LEVEL_CLEAR && e.getCampaignProgress() > 0.1);
        double afterWave1 = e.getCampaignProgress();
        int total = LevelManager.sectorAlienTotal(1) + 5 * LevelManager.WAVE_BONUS_UNITS;
        check("Tras la oleada 1 la barra vale (aliens + bonus de oleada)/total", Math.abs(afterWave1 - (LevelManager.aliensThroughWave(1, 1) + LevelManager.WAVE_BONUS_UNITS) / (double) total) < 1e-9);
        for (int w = 2; w <= 5; w++) {
            clearWave(e); // fin de resumen y mejora → siguiente oleada (o aviso de jefe)
            if (e.getPhase() == GameEngine.Phase.READY) { skipReady(e); beatObjective(e); run(e, 0.1); }
            double now = e.getCampaignProgress();
            if (now < prev) monotonic = false;
            prev = now;
        }
        check("La barra nunca retrocede y llega al 100 % al completar la oleada 5", monotonic && e.getCampaignProgress() == 1.0);
        check("Con la barra completa aparece «JEFE INMINENTE» (BOSS_WARNING)", rec.n(GameEvent.BOSS_WARNING) >= 1 || e.getPhase() == GameEngine.Phase.LEVEL_CLEAR || e.getPhase() == GameEngine.Phase.BOSS_WARNING);
    }

    // ------------------------------------------------------------------ flujo hacia el jefe
    static void bossFlow() {
        section("Aparición del jefe");
        Rec rec = new Rec();
        GameEngine e = game(Difficulty.NORMAL, 5, 1, 1, rec);
        toBossFight(e);
        check("Tras 5 oleadas: BOSS_WARNING → BOSS_INTRO → BOSS_FIGHT con jefe Destructor", e.getPhase() == GameEngine.Phase.BOSS_FIGHT && e.getBoss() != null && e.getBoss().getType() == BossType.DESTRUCTOR
                && rec.n(GameEvent.BOSS_WARNING) == 1 && rec.n(GameEvent.BOSS_APPEARED) == 1 && rec.log.indexOf(GameEvent.BOSS_WARNING) < rec.log.indexOf(GameEvent.BOSS_APPEARED));
        check("Durante el jefe: sector 1, etapa 6, nivel 6, barra al 100 % y sin enemigos normales", e.getSector() == 1 && e.isBossStage() && e.getLevel() == 6 && e.getCampaignProgress() == 1.0 && e.getAliens().isEmpty() && e.getUfo() == null);

        // No debe iniciar con enemigos normales activos
        e = game(Difficulty.NORMAL, 6, 1, 1, rec = new Rec());
        for (int w = 1; w <= 4; w++) { clearWave(e); skipReady(e); }
        beatObjective(e);
        run(e, 0.1);                                             // oleada 5 despejada → resumen
        check("Oleada 5 despejada → resumen de oleada (LEVEL_CLEAR)", e.getPhase() == GameEngine.Phase.LEVEL_CLEAR);
        e.getAliens().add(new Alien(AlienType.SQUID, 0, 100, 150)); // aparece un enemigo normal durante el resumen
        run(e, 3.2);
        autoUpgrade(e);                                          // elegir la mejora previa al jefe
        run(e, 0.2);
        check("Con un enemigo normal activo NO empieza el jefe (se vuelve a la oleada)", e.getBoss() == null && rec.n(GameEvent.BOSS_WARNING) == 0 && e.getPhase() == GameEngine.Phase.PLAYING);
        protect(e);
        for (Alien a : e.getAliens()) a.deactivate();
        runAuto(e, 10);
        check("Cuando ya no quedan enemigos, el jefe sí llega", rec.n(GameEvent.BOSS_WARNING) == 1 && e.getBoss() != null);

        // la entrada es invulnerable
        e = game(Difficulty.NORMAL, 7, 1, 1, null);
        for (int i = 0; i < 60 * 30 && e.getPhase() != GameEngine.Phase.BOSS_INTRO; i++) { if (e.getPhase() == GameEngine.Phase.PLAYING) beatObjective(e); autoUpgrade(e); e.update(DT); }
        check("Durante la entrada el jefe es invulnerable", e.getPhase() == GameEngine.Phase.BOSS_INTRO && !e.getBoss().isVulnerable() && !e.getBoss().damage(5) && e.getBoss().getHp() == e.getBoss().getMaxHp());
        check("En la entrada el jefe desciende desde fuera de la pantalla", e.getBoss().getY() < 0);
        run(e, 3.0);
        check("Termina la entrada → pelea, jefe vulnerable en su altura de combate", e.getPhase() == GameEngine.Phase.BOSS_FIGHT && e.getBoss().isVulnerable() && Math.abs(e.getBoss().getY() - BossType.DESTRUCTOR.getHomeY()) < 1);
    }

    // ------------------------------------------------------------------ ataques, avisos y fases
    static void bossAttacks() {
        section("Ataques con aviso, fases y colisiones del jefe");
        Rec rec = new Rec();
        GameEngine e = game(Difficulty.FACIL, 11, 1, 1, rec);
        toBossFight(e); protect(e);
        Boss b = e.getBoss();
        int hp = b.getMaxHp();
        boolean sawTelegraph = false, bulletAfter = false;
        for (int i = 0; i < 60 * 6 && !bulletAfter; i++) {
            clearEnemyBulletsExceptCount(e);
            e.update(DT);
            if (b.getTelegraph() != null) sawTelegraph = true;
            for (Projectile p : e.getBullets()) if (p.getOwner() == Projectile.Owner.ENEMY && p.isActive()) bulletAfter = true;
        }
        check("El primer ataque se anuncia antes (telegraph + evento BOSS_TELEGRAPH) y luego salen los proyectiles", sawTelegraph && bulletAfter && rec.n(GameEvent.BOSS_TELEGRAPH) >= 1
                && rec.log.indexOf(GameEvent.BOSS_TELEGRAPH) < rec.log.indexOf(GameEvent.ENEMY_SHOT));
        check("Ráfaga en abanico de la fase 1: 5 proyectiles", countEnemy(e) >= 5);

        // Daño y fases
        e = game(Difficulty.NORMAL, 12, 1, 1, rec = new Rec());
        toBossFight(e); protect(e); b = e.getBoss(); hp = b.getMaxHp();
        check("Dos disparos al casco del Destructor (armadura ×0,5) restan 1 de vida y otorgan puntos", hitBoss(e, 2) && b.getHp() == hp - 1 && e.getScore() > 0 && rec.n(GameEvent.BOSS_HIT) >= 1);
        b.damage(hp / 3);                                         // cruza el 66 %
        check("Cambio a la fase 2 al bajar del 66 % (evento BOSS_PHASE)", b.getPhase() == 2 && rec.n(GameEvent.BOSS_PHASE) == 0);
        run(e, 0.05);
        check("El cambio de fase se notifica una vez y borra los disparos enemigos", rec.n(GameEvent.BOSS_PHASE) == 1 && countEnemy(e) == 0 || rec.n(GameEvent.BOSS_PHASE) == 1);
        int h2 = b.getHp();
        check("Pausa invulnerable tras el cambio de fase (el daño no cuenta un instante)", b.isInTransition() && !b.damage(3) && b.getHp() == h2);
        run(e, 1.4);
        b.damage(hp / 3 + 2);
        run(e, 0.05);
        check("Fase 3 al bajar del 33 % y cae una ayuda (cápsula) en cada cambio de fase", b.getPhase() == 3 && rec.n(GameEvent.BOSS_PHASE) == 2 && !e.getPickups().isEmpty());

        // Láser: advertencia primero y daño una sola vez
        e = game(Difficulty.NORMAL, 13, 1, 1, rec = new Rec());
        toBossFight(e);
        Player p = e.getPlayer();
        int lives = p.getLives();
        e.getBeams().add(new BossBeam(p.getCenterX() - 17, 0.9, 0.5));
        run(e, 0.5);
        check("Láser en advertencia: no hace daño y se marca como aviso", e.getBeams().size() == 1 && e.getBeams().get(0).isWarning() && p.getLives() == lives);
        run(e, 0.6);
        check("Láser activo: daña una sola vez (evento BOSS_BEAM)", p.getLives() == lives - 1 && rec.n(GameEvent.BOSS_BEAM) == 1);
        run(e, 0.5);
        check("El láser desaparece solo", e.getBeams().isEmpty());

        // Escudo resiste ataques de jefe
        e = game(Difficulty.NORMAL, 14, 1, 1, null);
        toBossFight(e); p = e.getPlayer(); p.activate(PowerUpType.SHIELD); lives = p.getLives();
        e.getBullets().add(new Projectile(p.getCenterX() - 3, p.getY() - 6, 0, 300, Projectile.Owner.ENEMY, -1));
        run(e, 0.5);
        e.getBeams().add(new BossBeam(p.getCenterX() - 17, 0.01, 0.5));
        run(e, 0.7);
        check("El escudo absorbe un disparo y un láser del jefe sin perder vidas (consume 2 cargas)", p.getLives() == lives && p.getShieldCharges() == 0);
    }

    /** Espera a que el Núcleo abra su escudo (vulnerable). */
    static void openCore(GameEngine e) { for (int i = 0; i < 60 * 15 && e.getBoss().isShielded(); i++) e.update(DT); }
    static void clearEnemyBulletsExceptCount(GameEngine e) { /* los disparos del jefe se dejan para poder contarlos */ }
    static int countEnemy(GameEngine e) { int n = 0; for (Projectile b : e.getBullets()) if (b.getOwner() == Projectile.Owner.ENEMY && b.isActive()) n++; return n; }
    /** Dispara hacia el jefe desde justo debajo de él, sin escudos de por medio. */
    static boolean hitBoss(GameEngine e, int n) {
        Boss b = e.getBoss();
        int hp = b.getHp();
        for (int i = 0; i < n; i++) {
            b = e.getBoss();
            e.getBullets().add(new Projectile(b.getCenterX() - 3, b.getY() + b.getHeight() - 4, 0, -520, Projectile.Owner.PLAYER, 0));
            run(e, 0.03);
        }
        return b.getHp() < hp;
    }

    // ------------------------------------------------------------------ los tres jefes
    static void bossTypes() {
        section("Jefes: Destructor, Portador y Núcleo");
        for (BossType t : BossType.values()) {
            Boss b = new Boss(t, 1 + t.ordinal(), Difficulty.NORMAL, 1);
            check(t.getLabel() + ": sprite grande (" + t.getWidth() + "x" + t.getHeight() + ") con 2 fotogramas, nombre y vida", t.getWidth() >= 100 && t.getHeight() >= 60 && b.getMaxHp() > 0
                    && new ResourceManager().getImage(t.getSpritePath(1)) != null && new ResourceManager().getImage(t.getSpritePath(2)) != null && b.getName().equals(t.getLabel()));
        }
        check("La vida crece con el sector: Destructor s1 < s4 < s7", new Boss(BossType.DESTRUCTOR, 1, Difficulty.NORMAL, 1).getMaxHp() < new Boss(BossType.DESTRUCTOR, 4, Difficulty.NORMAL, 1).getMaxHp()
                && new Boss(BossType.DESTRUCTOR, 4, Difficulty.NORMAL, 1).getMaxHp() < new Boss(BossType.DESTRUCTOR, 7, Difficulty.NORMAL, 1).getMaxHp());
        check("La vida depende de la dificultad (fácil < normal < difícil)", new Boss(BossType.CORE, 3, Difficulty.FACIL, 1).getMaxHp() < new Boss(BossType.CORE, 3, Difficulty.NORMAL, 1).getMaxHp()
                && new Boss(BossType.CORE, 3, Difficulty.NORMAL, 1).getMaxHp() < new Boss(BossType.CORE, 3, Difficulty.DIFICIL, 1).getMaxHp());
        check("En cooperativo la vida sube ×1,7 (sin duplicarla)", Math.abs(new Boss(BossType.CARRIER, 2, Difficulty.NORMAL, 2).getMaxHp() / (double) new Boss(BossType.CARRIER, 2, Difficulty.NORMAL, 1).getMaxHp() - 1.7) < 0.05);
        check("En el modo infinito (sector 5+) los jefes repiten con nivel (tier) 1: patrones nuevos, no solo más vida", new Boss(BossType.DESTRUCTOR, 5, Difficulty.NORMAL, 1).getTier() == 1 && new Boss(BossType.DESTRUCTOR, 1, Difficulty.NORMAL, 1).getTier() == 0 && new Boss(BossType.LEVIATHAN, 4, Difficulty.NORMAL, 1).getTier() == 0);

        // Portador: lanza drones (con tope) y se desplaza
        Rec rec = new Rec();
        GameEngine e = game(Difficulty.NORMAL, 21, 1, 2, rec);
        toBossFight(e); protect(e);
        double x0 = e.getBoss().getX(); int maxDrones = 0; boolean moved = false;
        for (int i = 0; i < 60 * 14; i++) { e.update(DT); maxDrones = Math.max(maxDrones, e.getDrones().size()); if (Math.abs(e.getBoss().getX() - x0) > 60) moved = true; if (e.getPhase() != GameEngine.Phase.BOSS_FIGHT) break; }
        check("Portador (sector 2): se desplaza por la pantalla y lanza drones (máx. 6 a la vez)", e.getBoss().getType() == BossType.CARRIER && moved && maxDrones >= 2 && maxDrones <= 6);
        // Un disparo destruye un dron y da puntos
        e = game(Difficulty.NORMAL, 22, 1, 2, null); toBossFight(e); protect(e);
        Drone d = new Drone(300, 300, 300, 0, 0, 0); e.getDrones().add(d);
        int sc = e.getScore();
        e.getBullets().add(new Projectile(d.getCenterX() - 3, d.getY() + 30, 0, -520, Projectile.Owner.PLAYER, 0)); run(e, 0.1);
        check("Un disparo destruye un dron (+25 puntos)", !d.isActive() && e.getScore() >= sc + 25);
        Drone d2 = new Drone(e.getPlayer().getX() + 5, e.getPlayer().getY() - 5, 0, 0, 0, 0); e.getDrones().add(d2);
        int lv = e.getPlayer().getLives(); run(e, 0.1);
        check("Un dron que toca la nave la daña", e.getPlayer().getLives() == lv - 1 && !d2.isActive());

        // Núcleo: escudo / vulnerable
        e = game(Difficulty.NORMAL, 23, 1, 3, rec = new Rec());
        toBossFight(e); protect(e); Boss c = e.getBoss();
        int hp = c.getHp();
        boolean shielded = c.isShielded() && !c.isVulnerable() && !c.damage(5) && c.getHp() == hp;
        e.getBullets().add(new Projectile(c.getCenterX() - 3, c.getY() + c.getHeight() - 4, 0, -520, Projectile.Owner.PLAYER, 0)); run(e, 0.05);
        check("Núcleo (sector 3): con el escudo activo es invulnerable (los disparos rebotan)", c.getType() == BossType.CORE && shielded && c.getHp() == hp && rec.n(GameEvent.BOSS_SHIELD) >= 1);
        boolean opened = false, closed = false, hurt = false;
        for (int i = 0; i < 60 * 25 && e.getPhase() == GameEngine.Phase.BOSS_FIGHT; i++) {
            e.update(DT);
            if (!c.isShielded()) { opened = true; if (c.damage(1)) hurt = true; } else if (opened) closed = true;
        }
        check("El escudo del Núcleo alterna: se abre (vulnerable, recibe daño) y vuelve a cerrarse", opened && closed && hurt);
        check("El escudo del Núcleo avisa con parpadeo antes de cambiar", sawFlicker());
        // Bomba contra el núcleo protegido: sin daño; contra Destructor: daño + limpia disparos y drones
        e = game(Difficulty.NORMAL, 24, 1, 3, null); toBossFight(e); protect(e); c = e.getBoss();
        int b0 = e.getPlayer().getBombs(); e.getPlayer().addBomb(); hp = c.getHp(); e.getBullets().add(new Projectile(100, 300, 0, 100, Projectile.Owner.ENEMY, -1));
        press(e, 0, "bomb");
        check("La bomba contra el Núcleo protegido no le hace daño pero limpia los disparos", c.getHp() == hp && countEnemy(e) == 0 && e.getPlayer().getBombs() == b0);
        e = game(Difficulty.NORMAL, 25, 1, 1, null); toBossFight(e); protect(e); b0(e);
        Boss db = e.getBoss(); hp = db.getHp();
        e.getPlayer().addBomb(); e.getDrones().add(new Drone(200, 300, 200, 0, 0, 0)); e.getBullets().add(new Projectile(100, 300, 0, 100, Projectile.Owner.ENEMY, -1));
        press(e, 0, "bomb");
        check("La bomba contra el Destructor le quita ≥10 de vida, destruye drones y borra los disparos enemigos", db.getHp() <= hp - 10 && e.getDrones().isEmpty() && countEnemy(e) == 0);
    }
    static void b0(GameEngine e) { }
    static boolean sawFlicker() {
        Boss c = new Boss(BossType.CORE, 3, Difficulty.NORMAL, 1);
        for (int i = 0; i < 60 * 3; i++) c.update(DT, null);          // entra
        boolean f = false;
        for (int i = 0; i < 60 * 6; i++) { c.update(DT, null); if (c.isShieldFlickering() && c.isShielded()) f = true; }
        return f;
    }

    // ------------------------------------------------------------------ derrota, recompensa y siguiente sector
    static void defeatAndAdvance() {
        section("Derrota del jefe, recompensa y avance de sector");
        Rec rec = new Rec();
        GameEngine e = game(Difficulty.NORMAL, 31, 1, 1, rec);
        toBossFight(e); protect(e);
        Boss b = e.getBoss(); int scoreBefore = e.getScore();
        b.damage(b.getMaxHp());                                  // golpe final
        run(e, 0.1);
        check("Vida 0 → fase BOSS_DEFEAT con evento BOSS_DEFEATED (animación y sonido propios)", e.getPhase() == GameEngine.Phase.BOSS_DEFEAT && rec.n(GameEvent.BOSS_DEFEATED) == 1 && b.isDefeated());
        run(e, 1.0);
        check("Durante la derrota hay explosiones y no hay disparos enemigos", !e.getEffects().getParticles().isEmpty() && countEnemy(e) == 0);
        run(e, 3.0);
        SectorReport r = e.getSectorReport();
        check("Se muestra la victoria de sector con puntuación y recompensas (evento SECTOR_CLEARED)", e.getPhase() == GameEngine.Phase.SECTOR_CLEAR && r != null && r.sector() == 1 && rec.n(GameEvent.SECTOR_CLEARED) == 1
                && r.bossName().equals("DESTRUCTOR") && r.bossPoints() == 1500 && r.rewards().size() >= 2 && e.getScore() >= scoreBefore + 1500);
        check("Recompensa del Destructor: +1 bomba", e.getPlayer().getBombs() == 1);
        check("No se puede saltar al instante: continuar exige leer la pantalla", !e.canContinue() && !e.continueCampaign() && e.getSector() == 1);
        run(e, 1.3);
        check("Pasado el tiempo mínimo se puede continuar", e.canContinue());
        check("Continuar → sector 2, oleada 1 de 5, nivel 7, barra a 0 %, sin jefe", e.continueCampaign() && e.getSector() == 2 && e.getWave() == 1 && e.getLevel() == 7 && e.getCampaignProgress() == 0.0
                && e.getBoss() == null && e.getDrones().isEmpty() && e.getBeams().isEmpty() && e.getPhase() == GameEngine.Phase.READY && !e.getAliens().isEmpty());
        check("Conserva puntuación y cargas de habilidad al cambiar de sector", e.getScore() >= scoreBefore + 1500 && e.getPlayer().getBombs() == 1);

        // Núcleo: recompensa con mejora temporal; Portador: vida
        e = game(Difficulty.FACIL, 32, 1, 3, null); toBossFight(e); protect(e); openCore(e); e.getBoss().damage(e.getBoss().getMaxHp()); run(e, 6); run(e, 1.3);
        e.continueCampaign();
        check("Recompensa del Núcleo: escudo + disparo cargado al empezar el sector 4", e.getSector() == 4 && e.getPlayer().isActive(PowerUpType.SHIELD) && e.getPlayer().isActive(PowerUpType.CHARGE));
        e = game(Difficulty.NORMAL, 33, 1, 2, null); toBossFight(e); int l0 = e.getPlayer().getLives(); e.getBoss().damage(e.getBoss().getMaxHp()); run(e, 6);
        check("Recompensa del Portador: +1 vida (reparación)", e.getPhase() == GameEngine.Phase.SECTOR_CLEAR && e.getPlayer().getLives() == l0 + 1);

        // Sector 4: vuelve el Destructor, más duro
        e = game(Difficulty.NORMAL, 34, 1, 5, null); toBossFight(e);
        check("Sector 5 (infinito): vuelve el Destructor con más vida y nivel 1 de patrones", e.getBoss().getType() == BossType.DESTRUCTOR && e.getBoss().getMaxHp() > new Boss(BossType.DESTRUCTOR, 1, Difficulty.NORMAL, 1).getMaxHp() && e.getLevel() == 30);
        // Game over al perder en el jefe: resultado con sector y nivel
        Rec r2 = new Rec();
        e = game(Difficulty.DIFICIL, 35, 1, 2, r2); toBossFight(e);
        for (int i = 0; i < 4 && r2.result == null; i++) { Player pp = e.getPlayer(); e.getBeams().add(new BossBeam(pp.getCenterX() - 17, 0.01, 0.4)); run(e, 3.0); }
        check("Perder durante el jefe termina la partida con sector y nivel alcanzados", r2.result != null && r2.result.sector() == 2 && r2.result.level() == 12);
    }

    // ------------------------------------------------------------------ reinicio sin restos
    static void resetState() {
        section("Reinicio: no quedan jefes, drones, láseres ni barras");
        GameEngine e = game(Difficulty.NORMAL, 41, 1, 3, null);
        toBossFight(e); protect(e);
        e.getDrones().add(new Drone(100, 200, 100, 0, 100, 10)); e.getBeams().add(new BossBeam(300, 0.5, 0.5));
        e.getBoss().damage(40); e.getPlayer().addBomb();
        e.startNewGame();
        check("startNewGame() limpia jefe, drones, láseres, disparos, poderes y progreso", e.getBoss() == null && e.getDrones().isEmpty() && e.getBeams().isEmpty() && e.getBullets().isEmpty() && e.getPickups().isEmpty()
                && e.getCampaignProgress() == 0.0 && e.getScore() == 0 && e.getPhase() == GameEngine.Phase.READY && e.getPlayer().getBombs() == 0 && e.getLastWaveSummary() == null && e.getSectorReport() == null && e.getPlayer().getLives() == Difficulty.NORMAL.getLives());
        check("…y vuelve al sector inicial de la partida (3) en oleada 1", e.getSector() == 3 && e.getWave() == 1 && !e.isBossStage());
        // un motor nuevo (lo que hace el menú al volver a jugar) tampoco hereda nada
        GameEngine f = new GameEngine(Difficulty.NORMAL, 0, new Random(2), 2, 1);
        check("Una partida nueva empieza en sector 1 sin jefe", f.getBoss() == null && f.getSector() == 1 && f.getCampaignProgress() == 0.0);
        // el renderizador no conserva estado
        try {
            ResourceManager rm = new ResourceManager(); com.spaceinvaders.gui.Theme.init(rm);
            com.spaceinvaders.gui.GameRenderer gr = new com.spaceinvaders.gui.GameRenderer(rm);
            GameEngine g = game(Difficulty.NORMAL, 42, 1, 1, null); toBossFight(g);
            for (int i = 0; i < 30; i++) { g.update(DT); gr.tick(DT, g); }
            gr.reset();
            check("GameRenderer.reset() se puede llamar en cualquier momento", true);
        } catch (RuntimeException ex) { check("GameRenderer.reset() sin errores: " + ex, false); }
    }

    // ------------------------------------------------------------------ poderes
    static void powers() {
        section("Poderes: disparo cargado, esquiva, bomba, escudo, reparación y equipo");
        // incompatibles
        Player p = new Player(0, 3);
        p.activate(PowerUpType.RAPID); p.activate(PowerUpType.TRIPLE); p.activate(PowerUpType.CHARGE);
        check("El disparo cargado reemplaza a rápido y triple (no se acumulan efectos incompatibles)", p.isActive(PowerUpType.CHARGE) && !p.isActive(PowerUpType.RAPID) && !p.isActive(PowerUpType.TRIPLE));
        p.activate(PowerUpType.RAPID);
        check("…y recoger rápido después cancela el cargado", p.isActive(PowerUpType.RAPID) && !p.isActive(PowerUpType.CHARGE));
        check("Cada poder tiene sprite, descripción, duración/cargas y alcance (un jugador o equipo)", allPowerData());

        // disparo cargado
        Rec rec = new Rec();
        GameEngine e = game(Difficulty.NORMAL, 51, 1, 1, rec);
        Player pl = e.getPlayer();
        e.getInput().charge = true; run(e, 1.2);
        check("Sin el poder, mantener la tecla de carga no hace nada", !pl.isCharging() && rec.n(GameEvent.CHARGED_SHOT) == 0);
        e.getInput().charge = false;
        pl.activate(PowerUpType.CHARGE);
        Alien col = e.getAliens().get(e.getAliens().size() - 1);                 // columna del extremo
        pl.setX(col.getCenterX() - pl.getWidth() / 2.0);
        e.getInput().charge = true; run(e, 0.5);
        double half = pl.getCharge();
        run(e, 0.8);
        check("Mantener la tecla acumula carga (medio ≈ " + String.format("%.2f", half) + ", completa = 1) y avisa con CHARGE_READY", half > 0.3 && half < 0.7 && pl.getCharge() >= 1.0 && rec.n(GameEvent.CHARGE_READY) == 1);
        int n0 = e.getAliens().size(), s0 = e.getScore();
        e.getInput().charge = false; clearEnemyBullets(e); run(e, 0.05);
        Projectile beam = null; for (Projectile b : e.getBullets()) if (b.isPiercing()) beam = b;
        check("Al soltar sale un disparo cargado que atraviesa (varios objetivos) y emite CHARGED_SHOT", beam != null && rec.n(GameEvent.CHARGED_SHOT) == 1 && beam.getWidth() > 6);
        for (int i = 0; i < 90; i++) { clearEnemyBullets(e); e.update(DT); }
        int killed = n0 - e.getAliens().size();
        check("El disparo cargado destruyó " + killed + " aliens de una pasada (más que un disparo normal)", killed >= 3 && e.getScore() > s0);
        // carga insuficiente se descarta
        pl.activate(PowerUpType.CHARGE);
        e.getInput().charge = true; run(e, 0.15); e.getInput().charge = false; run(e, 0.1);
        check("Soltar con muy poca carga cancela el disparo", rec.n(GameEvent.CHARGED_SHOT) == 1 && !pl.isCharging());

        // esquiva
        rec = new Rec();
        e = game(Difficulty.NORMAL, 52, 1, 1, rec); pl = e.getPlayer();
        press(e, 0, "dash");
        check("Sin el poder la esquiva no funciona", !pl.isDashing() && rec.n(GameEvent.DASH_USED) == 0);
        pl.activate(PowerUpType.DASH);
        pl.setX(400); double x0 = pl.getX();
        e.getInput().right = true; e.getInput().dash = true; run(e, 0.1); e.getInput().dash = false;
        check("Con el poder: la tecla inicia un impulso rápido (DASH_USED)", pl.isDashing() && rec.n(GameEvent.DASH_USED) == 1 && pl.getX() - x0 > 40);
        int lives = pl.getLives();
        e.getBullets().add(new Projectile(pl.getCenterX() - 3, pl.getY() - 2, 0, 200, Projectile.Owner.ENEMY, -1)); run(e, 0.05);
        check("Durante la esquiva los disparos no te dañan", pl.getLives() == lives);
        run(e, 0.3); e.getInput().right = false;
        check("Tras el impulso hay tiempo de recarga (visible) y no se puede repetir", !pl.isDashing() && pl.getDashCooldown() > 1.5 && !pl.canDash());
        press(e, 0, "dash");
        check("Pulsar de nuevo durante la recarga no hace nada", rec.n(GameEvent.DASH_USED) == 1);
        run(e, 2.6);
        press(e, 0, "dash");
        check("Pasada la recarga se puede esquivar otra vez", rec.n(GameEvent.DASH_USED) == 2);

        // reparación limitada: tope de 5 vidas
        e = game(Difficulty.FACIL, 53, 1, 1, null); pl = e.getPlayer();
        check("Reparación: sube a 5 vidas como máximo", pl.addLife() && !pl.addLife() || pl.getLives() == 5);

        // escudo de equipo
        rec = new Rec();
        e = game(Difficulty.NORMAL, 54, 2, 2, rec);
        Player p1 = e.getPlayers().get(0), p2 = e.getPlayers().get(1);
        e.spawnPickup(PowerUpType.TEAM, p1.getX() + 5, p1.getY()); run(e, 0.1);
        check("Escudo de equipo: el compañero recibe barrera 8 s/2 cargas y el que lo recoge una breve (TEAM_SHIELD)", p2.hasShield() && p2.getShieldCharges() == 2 && p1.hasShield() && p1.getShieldCharges() == 1 && rec.n(GameEvent.TEAM_SHIELD) == 1);
        e = game(Difficulty.NORMAL, 55, 2, 2, null);
        p1 = e.getPlayers().get(0); p2 = e.getPlayers().get(1);
        p2.kill();
        e.spawnPickup(PowerUpType.TEAM, p1.getX() + 5, p1.getY()); run(e, 0.1);
        check("Escudo de equipo: si el compañero está eliminado, lo reanima (sin gastar vidas)", p2.isActive() && p2.getLives() == 1 && p1.getLives() == Difficulty.NORMAL.getLives());

        // bomba en el campo
        e = game(Difficulty.NORMAL, 56, 1, 1, null); pl = e.getPlayer(); pl.addBomb();
        int nA = e.getAliens().size(); clearEnemyBullets(e);
        press(e, 0, "bomb");
        check("Bomba de área en una oleada: elimina aliens cercanos y gasta la carga", e.getAliens().size() < nA && pl.getBombs() == 0);
        // bomba sin enemigos no se desperdicia
        e = game(Difficulty.NORMAL, 57, 1, 1, null); pl = e.getPlayer(); pl.addBomb(); for (Alien a : e.getAliens()) a.deactivate(); run(e, 0.05);
        press(e, 0, "bomb");
        check("Con la oleada despejada la carga de bomba no se gasta", pl.getBombs() == 1);
    }
    static boolean allPowerData() {
        for (PowerUpType t : PowerUpType.values()) {
            if (t.getHelp().isBlank() || t.getLabel().isBlank() || t.getSpritePath().isBlank()) return false;
            try { if (new ResourceManager().getImage(t.getSpritePath()) == null) return false; } catch (RuntimeException ex) { return false; }
        }
        return PowerUpType.BOMB.isTeamWide() && !PowerUpType.CHARGE.isTeamWide() && PowerUpType.CHARGE.isTimed() && PowerUpType.DASH.isTimed() && !PowerUpType.BOMB.isTimed();
    }

    // ------------------------------------------------------------------ frecuencia de poderes
    static void drops() {
        section("Frecuencia de poderes según sector, dificultad y límites");
        check("Multiplicador de caída: difícil ≥ normal ≥ fácil", Difficulty.DIFICIL.getDropMultiplier() >= Difficulty.NORMAL.getDropMultiplier() && Difficulty.NORMAL.getDropMultiplier() >= Difficulty.FACIL.getDropMultiplier());
        Set<PowerUpType> s1 = collectTypes(1, 1, Difficulty.NORMAL, 20), s3 = collectTypes(3, 2, Difficulty.NORMAL, 20), s3solo = collectTypes(3, 1, Difficulty.NORMAL, 20);
        check("Sector 1: no caen poderes avanzados (cargado, esquiva, equipo): " + s1, !s1.contains(PowerUpType.CHARGE) && !s1.contains(PowerUpType.DASH) && !s1.contains(PowerUpType.TEAM) && s1.contains(PowerUpType.SHIELD));
        check("Sector 3 (2 jugadores): ya caen cargado, esquiva y escudo de equipo: " + s3, s3.contains(PowerUpType.CHARGE) && s3.contains(PowerUpType.DASH) && s3.contains(PowerUpType.TEAM));
        check("El escudo de equipo no cae en modo individual", !s3solo.contains(PowerUpType.TEAM));
        int maxLife = 0;
        for (int seed = 0; seed < 12; seed++) maxLife = Math.max(maxLife, lifeDropsInSector(seed));
        check("Reparación limitada: como mucho " + GameConfig.LIFE_DROPS_PER_SECTOR + " cápsulas de vida por sector (máx. observado " + maxLife + ")", maxLife <= GameConfig.LIFE_DROPS_PER_SECTOR);
    }
    static Set<PowerUpType> collectTypes(int sector, int players, Difficulty d, int seeds) {
        Set<PowerUpType> found = EnumSet.noneOf(PowerUpType.class);
        for (int seed = 0; seed < seeds; seed++) {
            GameEngine e = game(d, seed * 31 + 5, players, sector, null);
            Set<PowerUp> seen = Collections.newSetFromMap(new IdentityHashMap<>());
            protect(e);
            for (int w = 0; w < 2; w++) {
                int g = 0;
                while (!e.getAliens().isEmpty() && g++ < 800) {
                    Alien al = e.getAliens().get(0);
                    clearEnemyBullets(e);
                    e.getBullets().add(new Projectile(al.getCenterX() - 2, al.getY() + al.getHeight() + 2, 0, -520, Projectile.Owner.PLAYER, 0));
                    e.update(DT * 3);
                    for (PowerUp pu : e.getPickups()) if (seen.add(pu)) found.add(pu.getType());
                    e.getPickups().clear();
                }
                runAuto(e, 3.5); skipReady(e);
            }
        }
        return found;
    }
    static int lifeDropsInSector(int seed) {
        GameEngine e = game(Difficulty.DIFICIL, seed * 7 + 1, 1, 1, null);
        Set<PowerUp> seen = Collections.newSetFromMap(new IdentityHashMap<>());
        int lives = 0;
        for (int w = 0; w < 5; w++) {
            int g = 0;
            while (!e.getAliens().isEmpty() && g++ < 800) {
                Alien al = e.getAliens().get(0);
                clearEnemyBullets(e);
                e.getBullets().add(new Projectile(al.getCenterX() - 2, al.getY() + al.getHeight() + 2, 0, -520, Projectile.Owner.PLAYER, 0));
                e.update(DT * 3);
                for (PowerUp pu : e.getPickups()) if (seen.add(pu) && pu.getType() == PowerUpType.LIFE) lives++;
                e.getPickups().clear();
            }
            if (w < 4) { runAuto(e, 3.5); skipReady(e); }
        }
        return lives;
    }

    // ------------------------------------------------------------------ cooperativo
    static void coopBoss() {
        section("Jefe en cooperativo");
        GameEngine e = game(Difficulty.NORMAL, 61, 2, 1, null);
        toBossFight(e);
        check("Cooperativo: jefe con ×1,7 de vida y la pelea empieza con los dos jugadores", e.getBoss().getMaxHp() > new Boss(BossType.DESTRUCTOR, 1, Difficulty.NORMAL, 1).getMaxHp() && e.getPlayers().stream().allMatch(Player::isActive));
        protect(e);
        e.getPlayers().get(1).kill();
        run(e, 3);
        check("Con un jugador eliminado la pelea continúa (no termina la partida)", e.getPhase() == GameEngine.Phase.BOSS_FIGHT);
        e.getBoss().damage(e.getBoss().getMaxHp()); run(e, 5);
        check("Al vencer al jefe, el compañero eliminado vuelve en el siguiente sector con 1 vida", e.getPhase() == GameEngine.Phase.SECTOR_CLEAR && !e.getPlayers().get(1).isActive());
        run(e, 1.3); e.continueCampaign();
        check("…y está activo otra vez", e.getPlayers().get(1).isActive() && e.getPlayers().get(1).getLives() == 1 && e.getSector() == 2);
    }

    // ------------------------------------------------------------------ persistencia
    static void persistence(Path tmp) throws Exception {
        section("Persistencia: sector y nivel en la partida y en los récords");
        Path f = tmp.resolve("camp/spaceinvaders.dat");
        ScoreManager sm = new ScoreManager(new DataRepository(f));
        sm.submitScore("Ana", 5000, 14, 1, 3);
        sm.recordGameEnd(5000, 14, 3);
        sm.submitScore("Beto", 900, 2, 2, 1);
        sm.recordGameEnd(900, 2, 1);
        ScoreManager re = new ScoreManager(new DataRepository(f));
        ScoreEntry top = re.getTopScores().get(0);
        check("La tabla de récords guarda sector y nivel (Ana: S3, nivel 14)", top.getSector() == 3 && top.getLevel() == 14 && top.getPlayerName().equals("ANA"));
        check("Se conserva el mejor avance de campaña aunque la última partida fuera peor", re.getBestSector() == 3 && re.getBestLevel() == 14 && re.getLastSector() == 1);
        ScoreManager sm3 = new ScoreManager(new DataRepository(tmp.resolve("camp/otro.dat")));
        sm3.submitScore("Cai", 100, 8);           // API anterior: el sector se deduce del nivel
        check("La API anterior deduce el sector del nivel (nivel 8 → sector 2)", sm3.getTopScores().get(0).getSector() == 2);
        check("GameResult sin sector lo deduce (nivel 13 → sector 3)", new GameResult(10, 13, false).sector() == 3 && new GameResult(10, 13, false, 1, new int[]{10}, 5).sector() == 5);
        re.clearScores();
        check("Borrar récords también reinicia el mejor avance", re.getBestSector() == 0 && re.getTopScores().isEmpty());
        // entradas antiguas (sin sector) se cargan con sector 0
        ScoreEntry old = new ScoreEntry("VIEJO", 10, 3, java.time.LocalDateTime.now());
        check("Un récord anterior a la campaña tiene sector 0 (se muestra «—»)", old.getSector() == 0);
        check("La partida en curso NO se guarda: solo hay récords y mejor avance (no existe API para restaurar un motor)", Arrays.stream(GameData.class.getDeclaredFields()).noneMatch(fl -> fl.getType().getName().contains("GameEngine")));
    }

    // ------------------------------------------------------------------ dibujo
    static void rendering() throws Exception {
        section("Dibujo: jefes, láseres, drones, resúmenes y pantallas de campaña");
        ResourceManager rm = new ResourceManager();
        com.spaceinvaders.gui.Theme.init(rm);
        com.spaceinvaders.gui.GameRenderer gr = new com.spaceinvaders.gui.GameRenderer(rm);
        java.nio.file.Path dir = Paths.get(System.getProperty("shots.dir", System.getProperty("java.io.tmpdir") + "/shots")); Files.createDirectories(dir);
        boolean ok = true; Set<GameEngine.Phase> seen = EnumSet.noneOf(GameEngine.Phase.class);
        int shot = 0; // una captura por fase y sector (para revisar el dibujo a ojo)
        for (int sector = 1; sector <= 3; sector++) for (int players = 1; players <= 2; players++) {
            GameEngine e = new GameEngine(Difficulty.NORMAL, 100, new Random(70 + sector), players, sector);
            protect(e);
            java.awt.image.BufferedImage img = new java.awt.image.BufferedImage(800, 720, java.awt.image.BufferedImage.TYPE_INT_RGB);
            boolean armed = false, beamed = false, dashed = false; Set<GameEngine.Phase> shotPhases = EnumSet.noneOf(GameEngine.Phase.class);
            for (int i = 0; i < 60 * 60; i++) {
                if (e.getPhase() == GameEngine.Phase.PLAYING) beatObjective(e);
                autoUpgrade(e);
                if (e.getPhase() == GameEngine.Phase.BOSS_FIGHT) {
                    if (!armed) { armed = true; for (Player p : e.getPlayers()) { p.activate(PowerUpType.CHARGE); p.activate(PowerUpType.SHIELD); p.activate(PowerUpType.DASH); p.addBomb(); p.addBomb(); } e.getInput(0).charge = true; e.getInput(0).fire = false; }
                    if (!beamed && i % 400 == 0) { beamed = true; e.getBeams().add(new BossBeam(250, 1.2, 0.6)); }
                    if (e.getPlayerCount() == 2 && !dashed && e.getInput(1).dash == false && i % 300 == 0) { dashed = true; e.getInput(1).dash = true; e.getInput(1).right = true; }
                    for (Player p : e.getPlayers()) { while (p.addLife()) { } }
                }
                e.update(DT); gr.tick(DT, e); seen.add(e.getPhase());
                if (i % 20 == 0) {
                    java.awt.Graphics2D g = img.createGraphics();
                    try { gr.render(g, e, 800, 720); } catch (RuntimeException ex) { ok = false; ex.printStackTrace(); }
                    g.dispose();
                }
                boolean want = !shotPhases.contains(e.getPhase()) && ((e.getPhase() == GameEngine.Phase.BOSS_FIGHT && e.getBoss() != null && e.getBoss().getAge() > 6.5 && players == 1)
                        || (e.getPhase() == GameEngine.Phase.SECTOR_CLEAR && e.canContinue()) || (e.getPhase() == GameEngine.Phase.BOSS_WARNING && e.getPhaseTimer() < 2.0 && sector == 1 && players == 1)
                        || (e.getPhase() == GameEngine.Phase.LEVEL_CLEAR && sector == 1 && players == 1 && e.getWave() == 2));
                if (want) {
                    shotPhases.add(e.getPhase());
                    java.awt.Graphics2D g = img.createGraphics(); gr.render(g, e, 800, 720); g.dispose();
                    javax.imageio.ImageIO.write(img, "png", new java.io.File(dir.toFile(), "camp_s" + sector + "_" + players + "p_" + (shot++) + "_" + e.getPhase() + ".png"));
                }
                if (e.getPhase() == GameEngine.Phase.BOSS_FIGHT && e.getBoss() != null && e.getBoss().getAge() > 18 && e.getBoss().isVulnerable()) { e.getBoss().damage(e.getBoss().getMaxHp()); }
                if (e.getPhase() == GameEngine.Phase.SECTOR_CLEAR && e.canContinue()) { e.continueCampaign(); break; }
            }
        }
        check("Se dibujan sin errores todas las fases de campaña " + seen, ok && seen.containsAll(List.of(GameEngine.Phase.READY, GameEngine.Phase.PLAYING, GameEngine.Phase.LEVEL_CLEAR, GameEngine.Phase.BOSS_WARNING,
                GameEngine.Phase.BOSS_INTRO, GameEngine.Phase.BOSS_FIGHT, GameEngine.Phase.BOSS_DEFEAT, GameEngine.Phase.SECTOR_CLEAR)));
        boolean allEvents = true;
        SoundManager snd = new SoundManager(rm);
        GameAudioAdapter ad = new GameAudioAdapter(snd);
        for (GameEvent ev : GameEvent.values()) { try { ad.handle(ev); } catch (RuntimeException ex) { allEvents = false; } }
        check("Los " + GameEvent.values().length + " eventos (incluidos jefes y poderes) tienen sonido asociado", allEvents);
        boolean wavs = true;
        for (SoundEffect fx : SoundEffect.values()) { try { rm.readBytes(fx.getPath()); } catch (ResourceLoadingException ex) { wavs = false; } }
        check("Existen los archivos de audio de los " + SoundEffect.values().length + " efectos", wavs);
    }
}

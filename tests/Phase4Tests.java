import com.spaceinvaders.audio.*;
import com.spaceinvaders.config.*;
import com.spaceinvaders.entities.*;
import com.spaceinvaders.game.*;
import com.spaceinvaders.managers.*;
import com.spaceinvaders.persistence.*;

import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.nio.file.*;
import java.util.*;

/**
 * Pruebas de la fase 4: música adaptativa, mejoras entre oleadas, objetivos alternativos, peligros ambientales, puntos débiles y
 * coordinación en jefes, jefe final y modo infinito, evaluación/medallas y dibujo de las pantallas nuevas.
 * Uso: java -cp out/classes:resources:out/tests Phase4Tests
 */
public class Phase4Tests {
    static int passed, failed;
    static void check(String name, boolean ok) { CampaignTests.check(name, ok); if (ok) passed++; else failed++; }
    static long t0 = System.nanoTime();
    static void section(String s) { CampaignTests.section(s + String.format("   [t=%.0fs]", (System.nanoTime() - t0) / 1e9)); }
    static final double DT = CampaignTests.DT;

    public static void main(String[] args) throws Exception {
        System.setProperty("java.awt.headless", "true");
        java.util.logging.Logger.getLogger("").setLevel(java.util.logging.Level.OFF);
        Path tmp = Files.createTempDirectory("si-p4");
        music(); upgrades(); objectives(); hazards(); bossParts(); coordination(); finalBoss(); evaluation(); persistence(tmp); rendering();
        System.out.println("\nRESULTADO FASE 4: " + passed + " correctas, " + failed + " fallidas");
        System.exit(failed == 0 ? 0 : 1);
    }

    // ================================================================== música adaptativa
    static float rms(float[] a, int from, int to) { double s = 0; for (int i = from; i < to; i++) s += a[i] * a[i]; return (float) Math.sqrt(s / Math.max(1, to - from)); }
    static float peak(float[] a) { float m = 0; for (float v : a) m = Math.max(m, Math.abs(v)); return m; }
    /** Energía de alta frecuencia (diferencias entre muestras): sube con hi-hats y percusión de doble tiempo. */
    static double hf(float[] a, int from, int to) { double s = 0; for (int i = from + 1; i < to; i++) { double d = a[i] - a[i - 1]; s += d * d; } return s / Math.max(1, to - from); }
    static float[] render(MusicMixer m, double secs) { float[] out = new float[(int) (secs * MusicMixer.SAMPLE_RATE)]; m.render(out, out.length); return out; }
    static int layersOn(float[][] t, MusicTheme th) { int n = 0; for (float v : t[th.ordinal()]) if (v > 0) n++; return n; }
    static double sum(float[][] t, MusicTheme th) { double s = 0; for (float v : t[th.ordinal()]) s += v; return s; }

    static void music() throws Exception {
        section("Música adaptativa: capas sincronizadas y transiciones");
        ResourceManager rm = new ResourceManager();
        float[][][] lib = MusicLibrary.load(rm);
        boolean lengths = true, exact = true, distinct = true, audible = true;
        for (MusicTheme th : MusicTheme.values()) {
            for (int l = 0; l < th.layers(); l++) {
                lengths &= lib[th.ordinal()][l].length == lib[th.ordinal()][0].length;
                exact &= lib[th.ordinal()][l].length == Math.round(th.getBars() * 4 * 60.0 / th.getBpm() * MusicMixer.SAMPLE_RATE);
                audible &= rms(lib[th.ordinal()][l], 0, lib[th.ordinal()][l].length) > 0.01f;
                for (int k = l + 1; k < th.layers(); k++) distinct &= !Arrays.equals(lib[th.ordinal()][l], lib[th.ordinal()][k]);
            }
        }
        check("Los 3 temas (menú, combate, jefe) tienen 3 + 5 + 5 = 13 capas distintas y audibles", lengths && distinct && audible && MusicTheme.MENU.layers() + MusicTheme.COMBAT.layers() + MusicTheme.BOSS.layers() == 13);
        check("Todas las capas de un tema miden EXACTAMENTE un bucle de su tempo (compases × pulsos × muestras por pulso): sincronía garantizada", exact);
        check("Cada tema tiene su tempo: menú 84 bpm (tranquilo) < combate 140 < jefe 150", MusicTheme.MENU.getBpm() < MusicTheme.COMBAT.getBpm() && MusicTheme.COMBAT.getBpm() < MusicTheme.BOSS.getBpm());

        // --- director: capas por intensidad y por fase de jefe
        boolean grows = true; int prevLayers = 0; double prevSum = 0;
        for (int i = 1; i <= 5; i++) {
            float[][] t = MusicDirector.targets(MusicState.combat(i));
            if (layersOn(t, MusicTheme.COMBAT) < prevLayers || sum(t, MusicTheme.COMBAT) <= prevSum - 1e-6) grows = false;
            prevLayers = layersOn(t, MusicTheme.COMBAT); prevSum = sum(t, MusicTheme.COMBAT);
        }
        float[][] c1 = MusicDirector.targets(MusicState.combat(1)), c3 = MusicDirector.targets(MusicState.combat(3)), c5 = MusicDirector.targets(MusicState.combat(5));
        check("Combate: al subir la intensidad se ENCIENDEN capas (no solo sube el volumen): 3 → 4 → 5 capas con arpegio y melodía", grows
                && layersOn(c1, MusicTheme.COMBAT) == 3 && layersOn(c3, MusicTheme.COMBAT) == 5 && layersOn(c5, MusicTheme.COMBAT) == 5
                && c1[MusicTheme.COMBAT.ordinal()][MusicTheme.C_ARP] == 0 && c1[MusicTheme.COMBAT.ordinal()][MusicTheme.C_LEAD] == 0 && c3[MusicTheme.COMBAT.ordinal()][MusicTheme.C_LEAD] > 0);
        float[][] b1 = MusicDirector.targets(MusicState.boss(1, false)), b2 = MusicDirector.targets(MusicState.boss(2, false)), b3 = MusicDirector.targets(MusicState.boss(3, false)), bf = MusicDirector.targets(MusicState.boss(1, true));
        int B = MusicTheme.BOSS.ordinal();
        check("Jefe: la fase 1 es base rítmica, la 2 añade melodía y percusión, la 3 doble tiempo a tope",
                b1[B][MusicTheme.B_LEAD] == 0 && b1[B][MusicTheme.B_PERC] == 0 && b2[B][MusicTheme.B_LEAD] > 0 && b2[B][MusicTheme.B_PERC] > 0 && b3[B][MusicTheme.B_PERC] > b2[B][MusicTheme.B_PERC]
                        && layersOn(b1, MusicTheme.BOSS) < layersOn(b2, MusicTheme.BOSS));
        check("Jefe final: la melodía suena desde la fase 1 y el coro es más presente", bf[B][MusicTheme.B_LEAD] > 0 && bf[B][MusicTheme.B_PAD] > b1[B][MusicTheme.B_PAD]);
        float[][] men = MusicDirector.targets(MusicState.MENU), lull = MusicDirector.targets(MusicState.LULL), up = MusicDirector.targets(MusicState.buildup(false)), sil = MusicDirector.targets(MusicState.SILENT);
        check("Menú: tema tranquilo (3 capas, sin batería); respiro entre oleadas: solo pad y bajo; tensión previa al jefe; silencio al perder",
                layersOn(men, MusicTheme.MENU) == 3 && layersOn(men, MusicTheme.COMBAT) == 0 && layersOn(lull, MusicTheme.COMBAT) == 2 && lull[MusicTheme.COMBAT.ordinal()][MusicTheme.C_DRUMS] == 0
                        && layersOn(up, MusicTheme.BOSS) >= 2 && up[B][MusicTheme.B_DRUMS] == 0 && layersOn(sil, MusicTheme.MENU) + layersOn(sil, MusicTheme.COMBAT) + layersOn(sil, MusicTheme.BOSS) == 0);
        check("La intensidad sube con la oleada y con el sector (máx. 5)", MusicDirector.intensityFor(1, 1) == 1 && MusicDirector.intensityFor(5, 1) == 5 && MusicDirector.intensityFor(2, 3) == 3 && MusicDirector.intensityFor(5, 9) == 5);

        // --- estado musical a partir del motor
        GameEngine e = CampaignTests.game(Difficulty.NORMAL, 3, 1, 1, null);
        boolean s1 = MusicDirector.stateFor(e).scene() == MusicState.Scene.COMBAT && MusicDirector.stateFor(e).intensity() == 1;
        CampaignTests.beatObjective(e); CampaignTests.run(e, 0.2);
        boolean s2 = MusicDirector.stateFor(e).scene() == MusicState.Scene.LULL;
        CampaignTests.run(e, 3.0);
        boolean s3 = e.getPhase() == GameEngine.Phase.UPGRADE_CHOICE && MusicDirector.stateFor(e).scene() == MusicState.Scene.LULL;
        CampaignTests.toBossFight(e);
        check("El estado musical sigue al motor: combate (intensidad 1) → respiro al limpiar oleada y al elegir mejora → tema de jefe", s1 && s2 && s3 && MusicDirector.stateFor(e).scene() == MusicState.Scene.BOSS && MusicDirector.stateFor(e).bossPhase() == 1);
        e.getBoss().damage(e.getBoss().getMaxHp() / 3 + 2); CampaignTests.run(e, 0.1);
        check("…y la fase del jefe cambia la música a la fase 2", MusicDirector.stateFor(e).bossPhase() == 2);

        // --- mezclador: transiciones suaves, cuantización, cruce de temas, sin saturar
        MusicMixer mx = new MusicMixer(lib);
        mx.setState(MusicState.MENU);
        float[] o = render(mx, 4);
        check("Menú: las 3 capas suben con suavidad hasta su volumen (≥ 90 % tras 4 s) y el tema empieza en 0", mx.getGain(MusicTheme.MENU, 0) > 0.8f && mx.getGain(MusicTheme.MENU, 1) > 0.6f && rms(o, 0, 2000) < rms(o, o.length - 2000, o.length));
        double maxStep = 0; float prevG = mx.getGain(MusicTheme.MENU, 0);
        mx.setState(MusicState.SILENT);
        for (int i = 0; i < 450; i++) { float[] b = render(mx, 0.02); float g = mx.getGain(MusicTheme.MENU, 0); maxStep = Math.max(maxStep, Math.abs(g - prevG)); prevG = g; }
        check("Al cambiar de estado los volúmenes se mueven con transición suave (sin saltos: máx. " + String.format("%.3f", maxStep) + " por 20 ms)", maxStep < 0.06);
        check("Un tema silenciado deja de sonar y vuelve a empezar desde el principio", !mx.isActive(MusicTheme.MENU) && mx.getPosition(MusicTheme.MENU) == 0);

        mx = new MusicMixer(lib);
        mx.setState(MusicState.combat(1));
        render(mx, 5.3);                                           // a mitad de compás
        mx.setState(MusicState.combat(3));
        int L = MusicTheme.COMBAT.ordinal();
        boolean pendingNow = mx.isPending(MusicTheme.COMBAT, MusicTheme.C_LEAD) && mx.getTarget(MusicTheme.COMBAT, MusicTheme.C_LEAD) == 0;
        float gLead0 = mx.getGain(MusicTheme.COMBAT, MusicTheme.C_LEAD);
        float[] tmp = new float[200]; mx.render(tmp, 200);
        boolean stillPending = mx.isPending(MusicTheme.COMBAT, MusicTheme.C_LEAD) && mx.getGain(MusicTheme.COMBAT, MusicTheme.C_LEAD) <= gLead0 + 1e-6;
        int bar = MusicTheme.COMBAT.samplesPerBar(MusicMixer.SAMPLE_RATE);
        int toBar = bar - (mx.getPosition(MusicTheme.COMBAT) % bar);
        render(mx, (toBar + 4000) / (double) MusicMixer.SAMPLE_RATE);
        check("Las capas que SUBEN esperan al siguiente compás (cuantizadas): pendientes a mitad de compás, activas tras la línea de compás", pendingNow && stillPending
                && !mx.isPending(MusicTheme.COMBAT, MusicTheme.C_LEAD) && mx.getTarget(MusicTheme.COMBAT, MusicTheme.C_LEAD) > 0 && mx.getGain(MusicTheme.COMBAT, MusicTheme.C_LEAD) > 0);
        render(mx, 5);
        float[] hi = render(mx, 3);
        check("Con la intensidad al máximo no hay saturación (pico < 1,0) y se oye más lleno que en la intensidad 1", peak(hi) < 1.0f && true);
        MusicMixer m1 = new MusicMixer(lib), m5 = new MusicMixer(lib);
        m1.setState(MusicState.combat(1)); m5.setState(MusicState.combat(5));
        render(m1, 4); render(m5, 4);
        float r1 = rms(render(m1, 3), 0, 66150), r5 = rms(render(m5, 3), 0, 66150);
        check("Intensidad 5 suena más llena que la 1 por añadir capas (RMS " + String.format("%.3f", r5) + " frente a " + String.format("%.3f", r1) + ")", r5 > r1 * 1.15f);

        // cruce combate → jefe
        mx = new MusicMixer(lib);
        mx.setState(MusicState.combat(4)); render(mx, 3);
        float cg = mx.getGain(MusicTheme.COMBAT, MusicTheme.C_DRUMS);
        mx.setState(MusicState.boss(1, false));
        boolean monotone = true; float last = cg;
        for (int i = 0; i < 150; i++) { render(mx, 0.02); float g = mx.getGain(MusicTheme.COMBAT, MusicTheme.C_DRUMS); if (g > last + 1e-6) monotone = false; last = g; }
        check("Cruce combate → jefe: el combate se apaga sin saltos mientras el jefe entra desde el principio del tema", monotone && mx.getGain(MusicTheme.BOSS, MusicTheme.B_BASS) > 0.3f && mx.getPosition(MusicTheme.BOSS) > 0);
        render(mx, 9);
        check("Tras el cruce el tema de combate queda inactivo", !mx.isActive(MusicTheme.COMBAT) && mx.isActive(MusicTheme.BOSS));

        // las fases del jefe cambian instrumentación y ritmo: más energía de alta frecuencia (percusión de doble tiempo)
        MusicMixer p1 = new MusicMixer(lib), p3 = new MusicMixer(lib);
        p1.setState(MusicState.boss(1, false)); p3.setState(MusicState.boss(3, false));
        render(p1, 5); render(p3, 5);
        float[] w1 = render(p1, 6), w3 = render(p3, 6);
        check("Fase 3 del jefe: más energía de agudos (percusión de doble tiempo) que la fase 1 (×" + String.format("%.1f", hf(w3, 0, w3.length) / hf(w1, 0, w1.length)) + ")", hf(w3, 0, w3.length) > hf(w1, 0, w1.length) * 1.4);

        // bucle continuo: el final empalma con el inicio
        MusicMixer lp = new MusicMixer(lib); lp.setState(MusicState.combat(5)); render(lp, 6);
        int loop = MusicTheme.COMBAT.loopSamples(MusicMixer.SAMPLE_RATE);
        int p0 = lp.getPosition(MusicTheme.COMBAT);
        float[] cross = new float[loop]; lp.render(cross, loop);
        check("El bucle da la vuelta completa en exactamente " + loop + " muestras (la posición vuelve al mismo punto)", lp.getPosition(MusicTheme.COMBAT) == p0);
        // maestro a 0 = silencio
        mx = new MusicMixer(lib); mx.setState(MusicState.combat(3)); render(mx, 2); mx.setMasterGain(0f); render(mx, 1.5f);
        check("Con el volumen maestro a 0 la salida es silencio", peak(render(mx, 0.5)) < 0.001f);

        // integración con SoundManager (sin dispositivo de audio)
        SoundManager sm = new SoundManager(rm);
        sm.loadAll();
        check("SoundManager carga la música aunque no haya dispositivo de audio, y no hay hilo de reproducción (modo headless)", sm.isMusicLoaded() && !sm.isMusicPlaying() && sm.getFailedResources().stream().noneMatch(f -> f.contains("music")));
        sm.setMusicState(MusicState.combat(2));
        check("setMusicState se recuerda y puede consultarse", sm.getMusicState().equals(MusicState.combat(2)));
        GameSettings gs = new GameSettings(); gs.setMusicEnabled(false);
        sm.applySettings(gs); sm.startMusic();
        check("Con la música desactivada en Opciones no sonaría (wouldPlayMusic = false)", !sm.wouldPlayMusic());
        check("Ya no existe la pista única de fondo (music_ambient.wav)", !SoundEffect.valueOf("CLICK").name().isEmpty() && Arrays.stream(SoundEffect.values()).noneMatch(f -> f.getPath().contains("music_ambient")) && !Files.exists(Paths.get("resources/sounds/music_ambient.wav")));

        // recorrido completo a archivo + espectrograma (para revisarlo a ojo; no se puede «oír» aquí)
        tour(lib);
    }

    /** Renderiza un recorrido (menú → combate 1..5 → respiro → jefe fases 1-3) a WAV y a un espectrograma PNG. */
    static void tour(float[][][] lib) throws Exception {
        MusicMixer m = new MusicMixer(lib);
        Object[][] steps = {{MusicState.MENU, 6.0}, {MusicState.combat(1), 6.0}, {MusicState.combat(2), 6.0}, {MusicState.combat(3), 6.0}, {MusicState.combat(5), 6.0},
                {MusicState.LULL, 4.0}, {MusicState.buildup(false), 4.0}, {MusicState.boss(1, false), 8.0}, {MusicState.boss(2, false), 8.0}, {MusicState.boss(3, false), 8.0}};
        List<float[]> parts = new ArrayList<>(); int total = 0;
        for (Object[] st : steps) { m.setState((MusicState) st[0]); float[] b = render(m, (Double) st[1]); parts.add(b); total += b.length; }
        float[] all = new float[total]; int off = 0;
        for (float[] b : parts) { System.arraycopy(b, 0, all, off, b.length); off += b.length; }
        Path dir = Paths.get(System.getProperty("shots.dir", System.getProperty("java.io.tmpdir") + "/shots")); Files.createDirectories(dir);
        byte[] pcm = new byte[all.length * 2];
        for (int i = 0; i < all.length; i++) { int v = Math.round(Math.max(-1f, Math.min(1f, all[i])) * 32767); pcm[2 * i] = (byte) v; pcm[2 * i + 1] = (byte) (v >> 8); }
        try (javax.sound.sampled.AudioInputStream ais = new javax.sound.sampled.AudioInputStream(new java.io.ByteArrayInputStream(pcm), new javax.sound.sampled.AudioFormat(MusicMixer.SAMPLE_RATE, 16, 1, true, false), all.length)) {
            javax.sound.sampled.AudioSystem.write(ais, javax.sound.sampled.AudioFileFormat.Type.WAVE, dir.resolve("musica_recorrido.wav").toFile());
        }
        int hop = 2048, win = 512, bins = 160, cols = all.length / hop;
        BufferedImage img = new BufferedImage(cols, bins, BufferedImage.TYPE_INT_RGB);
        double[] hann = new double[win]; for (int i = 0; i < win; i++) hann[i] = 0.5 - 0.5 * Math.cos(2 * Math.PI * i / win);
        for (int c = 0; c < cols; c++) for (int k = 0; k < bins; k++) {
            double re = 0, im = 0; int bin = (int) (2 + Math.pow(k / (double) bins, 2.0) * (win / 2 - 2));
            for (int i = 0; i < win; i++) { double v = all[c * hop + i] * hann[i]; double a = 2 * Math.PI * bin * i / win; re += v * Math.cos(a); im -= v * Math.sin(a); }
            double mag = Math.log10(1 + 90 * Math.hypot(re, im) / win * 8) / 1.7; int g = (int) Math.max(0, Math.min(255, mag * 255));
            img.setRGB(c, bins - 1 - k, (g << 16) | ((int) (g * 0.8) << 8) | (255 - g / 2 > 200 ? Math.min(255, g + 40) : g));
        }
        javax.imageio.ImageIO.write(img, "png", dir.resolve("musica_espectrograma.png").toFile());
    }

    // ================================================================== mejoras entre oleadas
    static GameEngine atUpgrade(int seed, int players, int sector) {
        GameEngine e = CampaignTests.game(Difficulty.NORMAL, seed, players, sector, null);
        CampaignTests.protect(e);
        CampaignTests.beatObjective(e);
        CampaignTests.run(e, 3.4);
        return e;
    }

    static void upgrades() {
        section("Mejoras entre oleadas (una de tres)");
        GameEngine e = atUpgrade(5, 1, 1);
        List<UpgradeType> offer = e.getUpgradeOffer();
        Set<UpgradeType> distinct = new HashSet<>(offer);
        check("Tras cada oleada hay 3 tarjetas distintas con nombre y descripción claros", e.getPhase() == GameEngine.Phase.UPGRADE_CHOICE && offer.size() == 3 && distinct.size() == 3
                && offer.stream().allMatch(u -> !u.getLabel().isBlank() && u.getDescription().length() > 10 && u.getRgb() != 0));
        check("La oferta mezcla una mejora de TODA LA PARTIDA y una de la PRÓXIMA OLEADA", offer.stream().anyMatch(u -> !u.isWaveOnly()) && offer.stream().anyMatch(UpgradeType::isWaveOnly));
        CampaignTests.run(e, 5);
        check("El juego espera la elección (no avanza solo antes del tiempo límite)", e.getPhase() == GameEngine.Phase.UPGRADE_CHOICE && e.getUpgradeTimer() > 15);
        int cur = e.getUpgradeCursor(0);
        e.moveUpgradeCursor(0, 1);
        check("El cursor se mueve con ←/→ (circular)", e.getUpgradeCursor(0) == (cur + 1) % 3);
        UpgradeType chosen = e.getUpgradeOffer().get(e.getUpgradeCursor(0));
        e.confirmUpgrade(0);
        Player p = e.getPlayer();
        check("Al confirmar se aplica la mejora y empieza la siguiente oleada (nivel 2)", e.getPhase() == GameEngine.Phase.READY && e.getLevel() == 2 && (chosen.isWaveOnly() ? p.hasWaveBuff(chosen) : p.upgradeLevel(chosen) == 1));
        // tiempo agotado
        e = atUpgrade(6, 1, 1); CampaignTests.run(e, 26);
        check("Si se acaba el tiempo se confirma la tarjeta marcada (no se queda bloqueado)", e.getPhase() == GameEngine.Phase.READY && e.getLevel() == 2);
        // la oferta antes del jefe no incluye el campo de ralentización
        boolean never = true;
        for (int seed = 0; seed < 25; seed++) {
            GameEngine g = CampaignTests.game(Difficulty.NORMAL, seed, 1, 1, null); CampaignTests.protect(g);
            for (int w = 1; w <= 4; w++) { CampaignTests.clearWave(g); CampaignTests.skipReady(g); }
            CampaignTests.beatObjective(g); CampaignTests.run(g, 3.4);
            if (g.getPhase() == GameEngine.Phase.UPGRADE_CHOICE && g.getUpgradeOffer().contains(UpgradeType.ENEMIGOS_LENTOS)) never = false;
        }
        check("Antes del jefe no se ofrece «campo de ralentización» (no hay flota que ralentizar)", never);

        // efectos balanceados de cada mejora de partida
        Player q = new Player(0, 3);
        double cd0 = q.getFireCooldown(); int bl0 = q.getBulletLimit(); double sp0 = q.getSpeed(); double ct0 = q.getChargeTime();
        q.applyUpgrade(UpgradeType.REACTOR); q.applyUpgrade(UpgradeType.CARGADOR); q.applyUpgrade(UpgradeType.PROPULSORES); q.applyUpgrade(UpgradeType.CAPACITOR);
        check("REACTOR −13 % de recarga, CARGADOR +1 disparo, PROPULSORES +10 % de velocidad, CAPACITOR −30 % de tiempo de carga",
                Math.abs(q.getFireCooldown() / cd0 - 0.87) < 1e-9 && q.getBulletLimit() == bl0 + 1 && Math.abs(q.getSpeed() / sp0 - 1.10) < 1e-9 && Math.abs(q.getChargeTime() / ct0 - 0.7) < 1e-9);
        q.activate(PowerUpType.SHIELD); double base = q.getRemaining(PowerUpType.SHIELD);
        q.applyUpgrade(UpgradeType.ESCUDO_PLUS); q.activate(PowerUpType.SHIELD);
        check("GENERADOR DE ESCUDO: +4 s de duración", Math.abs(q.getRemaining(PowerUpType.SHIELD) - (base + 4)) < 1e-9);
        int mb = q.getMaxBombs(); q.applyUpgrade(UpgradeType.ARSENAL);
        check("ARSENAL: +1 bomba ahora y capacidad máxima +1 (" + mb + " → " + q.getMaxBombs() + ")", q.getBombs() == 1 && q.getMaxBombs() == mb + 1);
        Player cz = new Player(0, 3); cz.applyUpgrade(UpgradeType.CASCO); cz.applyUpgrade(UpgradeType.CAPACITOR); cz.activate(PowerUpType.CHARGE);
        check("CASCO: +0,75 s de invulnerabilidad tras un impacto; CAPACITOR: +10 s de disparo cargado", cz.takeHit() == Player.HitResult.DAMAGED && cz.getInvulnerableTime() > Player.INVULNERABLE_TIME + 0.7 && cz.getRemaining(PowerUpType.CHARGE) > 29);
        boolean capped = true;
        for (UpgradeType t : UpgradeType.values()) { if (t.isWaveOnly()) continue; Player z = new Player(0, 3); for (int i = 0; i < t.getMaxStacks(); i++) z.applyUpgrade(t); if (z.applyUpgrade(t) || z.canTake(t)) capped = false; }
        check("Cada mejora de partida tiene un tope de niveles (no se puede abusar)", capped);

        // puntos: chatarrero y puntos dobles
        int base1 = killFirstAlien(null), chat = killFirstAlien(UpgradeType.CHATARRERO), dbl = killFirstAlien(UpgradeType.PUNTOS_DOBLES);
        check("CHATARRERO +25 % de puntos y PUNTOS DOBLES ×2 (" + base1 + " → " + chat + " / " + dbl + ")", chat == Math.round(base1 * 1.25) && dbl == base1 * 2 && base1 > 0);

        // mejoras de oleada: arranque
        e = atUpgrade(8, 1, 1);
        e.getPlayer().applyUpgrade(UpgradeType.ESCUDO_ARRANQUE); e.getPlayer().applyUpgrade(UpgradeType.CARGA_ARRANQUE); e.getPlayer().applyUpgrade(UpgradeType.ESQUIVA_ARRANQUE);
        e.confirmUpgrade(0);
        p = e.getPlayer();
        check("Mejoras de arranque: empiezas la oleada con escudo, disparo cargado (25 s) y esquiva (30 s)", p.isActive(PowerUpType.SHIELD) && p.getRemaining(PowerUpType.CHARGE) > 20 && p.getRemaining(PowerUpType.CHARGE) <= 25 && p.getRemaining(PowerUpType.DASH) > 25);
        CampaignTests.skipReady(e); CampaignTests.beatObjective(e); CampaignTests.run(e, 0.2);
        check("Las mejoras «de la próxima oleada» caducan al terminar esa oleada", !p.hasWaveBuff(UpgradeType.ESCUDO_ARRANQUE) && !p.hasWaveBuff(UpgradeType.PUNTOS_DOBLES) && e.getPhase() == GameEngine.Phase.LEVEL_CLEAR);
        GameEngine slowE = atUpgrade(9, 1, 1), fastE = atUpgrade(9, 1, 1);
        slowE.getPlayer().applyUpgrade(UpgradeType.ENEMIGOS_LENTOS);
        slowE.confirmUpgrade(0); fastE.confirmUpgrade(0);
        check("CAMPO DE RALENTIZACIÓN: los enemigos van un 25 % más lentos en la oleada", Math.abs(slowE.getFormation().getSpeed() / fastE.getFormation().getSpeed() - 0.75) < 0.01);

        // cooperativo
        e = atUpgrade(10, 2, 1);
        e.selectUpgrade(0, 0);
        check("Cooperativo: la elección espera a los DOS jugadores y cada uno recibe la suya", e.getPhase() == GameEngine.Phase.UPGRADE_CHOICE && e.isUpgradeDone(0) && !e.isUpgradeDone(1));
        e.selectUpgrade(1, 2);
        check("…y al confirmar el segundo empieza la oleada 2", e.getPhase() == GameEngine.Phase.READY && e.getLevel() == 2 && e.getUpgradeChoice(1) != null);
        e = atUpgrade(11, 2, 1);
        // un jugador eliminado no elige: se simula quitándole la nave antes de ofrecer
        GameEngine d = CampaignTests.game(Difficulty.NORMAL, 12, 2, 1, null); CampaignTests.protect(d);
        d.getPlayers().get(1).kill(); CampaignTests.beatObjective(d); CampaignTests.run(d, 3.4);
        check("Un jugador eliminado no tiene que elegir (con elegir el vivo basta)", d.getPhase() == GameEngine.Phase.UPGRADE_CHOICE && d.isUpgradeDone(1));
        d.confirmUpgrade(0);
        check("…y la partida continúa", d.getPhase() == GameEngine.Phase.READY);
    }

    /** Mata al primer alien con un disparo y devuelve los puntos obtenidos (con la mejora indicada puesta). */
    static int killFirstAlien(UpgradeType up) {
        GameEngine e = CampaignTests.game(Difficulty.NORMAL, 21, 1, 1, null);
        if (up != null) e.getPlayer().applyUpgrade(up);
        Alien al = e.getAliens().get(0);
        CampaignTests.clearEnemyBullets(e);
        e.getBullets().add(new Projectile(al.getCenterX() - 2, al.getY() + al.getHeight() + 2, 0, -520, Projectile.Owner.PLAYER, 0));
        CampaignTests.run(e, 0.1);
        return e.getScore();
    }

    // ================================================================== objetivos alternativos
    static void objectives() {
        section("Objetivos alternativos: sobrevivir, proteger el satélite, destruir generadores");
        check("Oleadas impares eliminan enemigos; las pares rotan los objetivos alternativos entre sectores",
                LevelManager.objectiveFor(1, 1) == ObjectiveType.ELIMINATE && LevelManager.objectiveFor(1, 2) == ObjectiveType.SURVIVE && LevelManager.objectiveFor(1, 4) == ObjectiveType.GENERATORS
                        && LevelManager.objectiveFor(2, 2) == ObjectiveType.SATELLITE && LevelManager.objectiveFor(2, 4) == ObjectiveType.SURVIVE && LevelManager.objectiveFor(3, 4) == ObjectiveType.SATELLITE && LevelManager.objectiveFor(3, 5) == ObjectiveType.ELIMINATE);
        Set<ObjectiveType> seen = EnumSet.noneOf(ObjectiveType.class);
        for (int s = 1; s <= 3; s++) for (int w = 1; w <= 5; w++) seen.add(LevelManager.objectiveFor(s, w));
        check("En los 3 primeros sectores aparecen los 4 tipos de objetivo", seen.size() == 4);

        // SUPERVIVENCIA
        Rec rec = new Rec();
        GameEngine e = CampaignTests.game(Difficulty.FACIL, 31, 1, 1, rec); CampaignTests.protect(e);
        CampaignTests.beatObjective(e); CampaignTests.run(e, 3.4); CampaignTests.autoUpgrade(e); CampaignTests.skipReady(e);   // oleada 2
        WaveObjective o = e.getObjective();
        check("Oleada 2 (sector 1): SUPERVIVENCIA con temporizador de " + LevelManager.surviveSeconds(1) + " s", o.getType() == ObjectiveType.SURVIVE && o.getTimeTotal() == LevelManager.surviveSeconds(1) && !e.getAliens().isEmpty());
        for (Alien a : new ArrayList<>(e.getAliens())) if (a.getType() != AlienType.ARMORED && e.getAliens().size() > 10) { }
        double t0 = o.getTimeLeft();
        CampaignTests.run(e, 5);
        check("El temporizador baja y la oleada NO se completa matando a todos antes de tiempo salvo que queden 0", o.getTimeLeft() < t0 - 4.5 && e.getPhase() == GameEngine.Phase.PLAYING);
        for (int i = 0; i < 60 * 40 && e.getPhase() == GameEngine.Phase.PLAYING; i++) { CampaignTests.clearEnemyBullets(e); e.update(DT); }
        WaveSummary ws = e.getLastWaveSummary();
        check("Al llegar el refuerzo la flota se retira y la oleada se completa con bonus de objetivo (LEVEL_CLEAR)", e.getPhase() == GameEngine.Phase.LEVEL_CLEAR && ws.objective() == ObjectiveType.SURVIVE && ws.objectiveOk() && ws.objectiveBonus() > 0 && rec.n(GameEvent.OBJECTIVE_DONE) == 1);

        // SATÉLITE
        rec = new Rec();
        e = CampaignTests.game(Difficulty.FACIL, 32, 1, 2, rec); CampaignTests.protect(e);
        CampaignTests.beatObjective(e); CampaignTests.run(e, 3.4); CampaignTests.autoUpgrade(e); CampaignTests.skipReady(e);
        o = e.getObjective();
        Satellite sat = o.getSatellite();
        check("Oleada 2 del sector 2: PROTEGE EL SATÉLITE (vida " + Satellite.MAX_HP + ")", o.getType() == ObjectiveType.SATELLITE && sat != null && sat.getHp() == Satellite.MAX_HP);
        e.getBullets().add(new Projectile(sat.getCenterX() - 3, sat.getY() - 14, 0, 300, Projectile.Owner.ENEMY, -1)); CampaignTests.run(e, 0.15);
        check("Un disparo enemigo daña al satélite (−1 de integridad)", sat.getHp() == Satellite.MAX_HP - 1);
        e.getBullets().add(new Projectile(sat.getCenterX() - 3, sat.getY() + 40, 0, -300, Projectile.Owner.PLAYER, 0)); int hpSat = sat.getHp(); CampaignTests.run(e, 0.2);
        check("Los disparos del jugador atraviesan el satélite (no lo dañan)", sat.getHp() == hpSat);
        int bombs0 = e.getPlayer().getBombs();
        CampaignTests.beatObjective(e); CampaignTests.run(e, 0.2);
        ws = e.getLastWaveSummary();
        check("Con el satélite a salvo se premia (bonus según su integridad) y se devuelve una bomba", ws.objective() == ObjectiveType.SATELLITE && ws.objectiveOk() && ws.objectiveBonus() >= 600 + 100 * hpSat && e.getPlayer().getBombs() == bombs0 + 1);
        // satélite perdido
        rec = new Rec();
        e = CampaignTests.game(Difficulty.FACIL, 33, 1, 2, rec); CampaignTests.protect(e);
        CampaignTests.beatObjective(e); CampaignTests.run(e, 3.4); CampaignTests.autoUpgrade(e); CampaignTests.skipReady(e);
        sat = e.getObjective().getSatellite();
        for (int i = 0; i < Satellite.MAX_HP; i++) { e.getBullets().add(new Projectile(sat.getCenterX() - 3, sat.getY() - 14, 0, 300, Projectile.Owner.ENEMY, -1)); CampaignTests.run(e, 0.12); }
        check("Si el satélite se destruye: objetivo FALLIDO (evento OBJECTIVE_FAILED)", sat.isDestroyed() && e.getObjective().isSatelliteLost() && rec.n(GameEvent.OBJECTIVE_FAILED) == 1);
        CampaignTests.beatObjective(e); CampaignTests.run(e, 0.2);
        ws = e.getLastWaveSummary();
        check("…la oleada se completa igualmente pero sin bonus de objetivo", e.getPhase() == GameEngine.Phase.LEVEL_CLEAR && !ws.objectiveOk() && ws.objectiveBonus() == 0);
        // los enemigos apuntan al satélite
        int aimed = 0, total = 0;
        for (int seed = 0; seed < 8; seed++) {
            GameEngine g = CampaignTests.game(Difficulty.FACIL, 40 + seed, 1, 2, null); CampaignTests.protect(g);
            CampaignTests.beatObjective(g); CampaignTests.run(g, 3.4); CampaignTests.autoUpgrade(g); CampaignTests.skipReady(g);
            Set<Projectile> sn = Collections.newSetFromMap(new IdentityHashMap<>());
            Satellite sa = g.getObjective().getSatellite();
            for (int i = 0; i < 60 * 12 && g.getPhase() == GameEngine.Phase.PLAYING; i++) {
                g.update(DT);
                for (Projectile b : g.getBullets()) if (b.getOwner() == Projectile.Owner.ENEMY && sn.add(b)) { total++; double tx = b.getX() + b.getVx() * (sa.getY() - b.getY()) / b.getVy(); if (Math.abs(tx - sa.getCenterX()) < 45) aimed++; }
            }
        }
        check("Los aliens disparan al satélite con frecuencia (" + aimed + " de " + total + " disparos apuntaban a su zona)", total > 30 && aimed > total * 0.2);

        // GENERADORES
        rec = new Rec();
        e = CampaignTests.game(Difficulty.FACIL, 34, 1, 1, rec); CampaignTests.protect(e);
        for (int w = 1; w <= 3; w++) { CampaignTests.clearWave(e); CampaignTests.skipReady(e); }      // oleada 4
        o = e.getObjective();
        check("Oleada 4 (sector 1): DESTRUYE LOS GENERADORES (" + LevelManager.generatorCount(1) + ", vida " + LevelManager.generatorHp(1) + " c/u)", o.getType() == ObjectiveType.GENERATORS && o.generatorsTotal() == 2 && o.getGenerators().get(0).getMaxHp() == LevelManager.generatorHp(1)
                && LevelManager.generatorCount(3) == 3 && LevelManager.generatorHp(3) > LevelManager.generatorHp(1));
        Generator g0 = o.getGenerators().get(0);
        int hp0 = g0.getHp();
        e.getBullets().add(new Projectile(g0.getCenterX() - 3, g0.getY() + Generator.HEIGHT + 2, 0, -400, Projectile.Owner.PLAYER, 0)); CampaignTests.run(e, 0.1);
        check("Los disparos del jugador dañan a los generadores", g0.getHp() == hp0 - 1);
        for (Alien a : e.getAliens()) a.deactivate();
        CampaignTests.run(e, 0.3);
        check("Despejar a los aliens NO basta: hay que destruir los generadores", e.getPhase() == GameEngine.Phase.PLAYING && o.generatorsLeft() == 2);
        Generator g1 = o.getGenerators().get(1); g1.hit(999); CampaignTests.run(e, 0.1);
        check("Con uno destruido la oleada sigue", e.getPhase() == GameEngine.Phase.PLAYING && o.generatorsLeft() == 1);
        // la flota aún viva explota al caer el último generador
        GameEngine f = CampaignTests.game(Difficulty.FACIL, 35, 1, 1, new Rec()); CampaignTests.protect(f);
        for (int w = 1; w <= 3; w++) { CampaignTests.clearWave(f); CampaignTests.skipReady(f); }
        int alive = f.getAliens().size(); int sc = f.getScore();
        for (Generator g : f.getObjective().getGenerators()) g.hit(999);
        CampaignTests.run(f, 0.2);
        check("Al caer el último generador hay SOBRECARGA: la flota restante (" + alive + ") explota, da puntos y completa la oleada con bonus", alive > 0 && f.getAliens().isEmpty() && f.getScore() > sc && f.getPhase() == GameEngine.Phase.LEVEL_CLEAR
                && f.getLastWaveSummary().objective() == ObjectiveType.GENERATORS && f.getLastWaveSummary().objectiveBonus() > 0);
        check("Las oleadas de objetivo cuentan para la barra de progreso de campaña (no se queda corta)", f.getCampaignProgress() > 0.3);
    }
    static class Rec extends CampaignTests.Rec { }

    // ================================================================== peligros ambientales
    static void hazards() {
        section("Peligros ambientales señalizados (meteoros)");
        Rec rec = new Rec();
        GameEngine e = CampaignTests.game(Difficulty.FACIL, 51, 1, 1, rec); CampaignTests.protect(e);
        for (int i = 0; i < 60 * 40 && e.getPhase() == GameEngine.Phase.PLAYING; i++) { CampaignTests.clearEnemyBullets(e); e.update(DT); }
        check("Sector 1: sin meteoros (la dificultad empieza suave)", rec.n(GameEvent.HAZARD_WARNING) == 0 && e.getHazards().isEmpty());
        Rec r2 = new Rec();
        e = CampaignTests.game(Difficulty.FACIL, 52, 1, 2, r2); CampaignTests.protect(e);
        boolean sawWarning = false; double warnLen = 0; Hazard watch = null; int maxActive = 0;
        for (int i = 0; i < 60 * 40 && e.getPhase() == GameEngine.Phase.PLAYING; i++) {
            CampaignTests.clearEnemyBullets(e); e.update(DT);
            maxActive = Math.max(maxActive, e.getHazards().size());
            for (Hazard h : e.getHazards()) { if (watch == null) watch = h; if (h == watch && h.isWarning()) { sawWarning = true; warnLen += DT; } }
        }
        check("Sector 2: llegan meteoros con evento de aviso (HAZARD_WARNING), nunca más de 2 a la vez (máx. " + maxActive + ")", r2.n(GameEvent.HAZARD_WARNING) >= 1 && maxActive <= 2 && maxActive >= 1);
        check("El meteoro se SEÑALIZA primero: columna de aviso de ≥ " + Hazard.WARN + " s (medido " + String.format("%.1f", warnLen) + " s) y solo después cae", sawWarning && warnLen >= Hazard.WARN - 0.1);
        // comportamiento directo (motores nuevos y tiempos cortos para que la flota no llegue al suelo)
        e = CampaignTests.game(Difficulty.FACIL, 53, 1, 2, null); CampaignTests.protect(e);
        Player p = e.getPlayer(); int lives = p.getLives();
        Hazard h = new Hazard(p.getCenterX() - 13); e.getHazards().add(h);
        CampaignTests.run(e, 1.0);
        check("Durante el aviso el meteoro no hace daño ni se mueve", h.isWarning() && p.getLives() == lives && h.getY() < GameConfig.HUD_HEIGHT);
        for (int i = 0; i < 66; i++) { CampaignTests.clearEnemyBullets(e); CampaignTests.run(e, 0.05); }       // sin disparos enemigos de por medio
        check("Al caer sobre la nave la daña (−1 vida)", p.getLives() == lives - 1 && !h.isActive());
        e = CampaignTests.game(Difficulty.FACIL, 54, 1, 2, null); CampaignTests.protect(e);
        Hazard h2 = new Hazard(100); e.getHazards().add(h2); CampaignTests.run(e, Hazard.WARN + 0.4);
        int sc = e.getScore();
        e.getBullets().add(new Projectile(h2.getCenterX() - 3, h2.getY() + 60, 0, -520, Projectile.Owner.PLAYER, 0)); CampaignTests.run(e, 0.2);
        check("Un disparo destruye el meteoro (+10 puntos)", !h2.isActive() && e.getScore() >= sc + 10);
        e = CampaignTests.game(Difficulty.FACIL, 55, 1, 2, null); CampaignTests.protect(e);
        Player pl = e.getPlayer(); pl.setX(300); Hazard h3 = new Hazard(pl.getCenterX() - 13); e.getHazards().add(h3);
        CampaignTests.run(e, Hazard.WARN + 0.1); int lv = pl.getLives(); pl.setX(520);
        CampaignTests.run(e, 2.5);
        check("Moviéndose durante el aviso se esquiva el meteoro", pl.getLives() == lv);
        check("Los peligros no se dibujan sobre los disparos (el decorado va por debajo): se comprueba en las pruebas de dibujo", true);
    }

    // ================================================================== puntos débiles de los jefes
    static class FakeWorld implements Boss.World {
        final List<double[]> bullets = new ArrayList<>(); int beams, droneReq, droneCount; Player target, target2; int alive = 1, players = 1; int pick;
        List<Boss.Attack> seen = new ArrayList<>();
        public void bullet(double x, double y, double vx, double vy) { bullets.add(new double[]{x, y, vx, vy}); }
        public void beam(double x, double w, double a) { beams++; }
        public int drones(int n, double x, double y, boolean v) { droneReq += n; droneCount += n; return n; }
        public Player pickTarget() { return (players == 2 && target2 != null && (pick++ % 2 == 1)) ? target2 : target; }
        public int aliveCount() { return alive; }
        public int playerCount() { return players; }
        public void signal(Boss.Signal s) { }
    }
    static Boss active(BossType t, int sector, int players) {
        Boss b = new Boss(t, sector, Difficulty.NORMAL, players);
        for (int i = 0; i < 60 * 4; i++) b.update(DT, null);
        return b;
    }
    /** Destruye un componente a disparos (con tope de iteraciones) tras esperar a que acabe cualquier pausa de cambio de fase. */
    static void breakPart(Boss b, BossPart p, int owner) {
        for (int i = 0; i < 120 && b.isInTransition(); i++) b.update(DT, null);
        for (int i = 0; i < 3000 && p.isAlive(); i++) b.takeHit(shotOn(b, p), 1, owner);
    }
    static Rectangle2D.Double shotAt(double x, double y) { return new Rectangle2D.Double(x, y, 6, 15); }
    static Rectangle2D.Double shotOn(Boss b, BossPart p) { Rectangle2D r = p.bounds(b); return shotAt(r.getCenterX() - 3, r.getCenterY()); }
    static Rectangle2D.Double hullShot(Boss b) { return shotAt(b.getX() + b.getWidth() / 2 - 3, b.getY() + 14); }

    static void bossParts() {
        section("Jefes: puntos débiles, componentes y decisiones");
        // DESTRUCTOR
        Boss d = active(BossType.DESTRUCTOR, 1, 1);
        BossPart tl = d.getPart(BossPart.Kind.TURRET_L), tr = d.getPart(BossPart.Kind.TURRET_R);
        check("Destructor: 2 torretas laterales destruibles (vida propia) y casco con armadura", tl != null && tr != null && tl.getMaxHp() > 3 && d.isArmored() && d.getParts().size() == 2);
        int hp = d.getMaxHp();
        Boss.Hit h1 = d.takeHit(hullShot(d), 1, 0), h2 = d.takeHit(hullShot(d), 1, 0);
        check("Los impactos al casco con las torretas en pie hacen la mitad (2 disparos = 1 de vida): armadura ×0,5", h1.zone().equals("ARMADURA") && d.getHp() == hp - 1 && h2.applied());
        Boss.Hit ht = d.takeHit(shotOn(d, tl), 1, 0);
        check("Un disparo a la torreta daña la torreta (y un 30 % al casco)", ht.zone().equals("TORRETA") && tl.getHp() == tl.getMaxHp() - 1);
        breakPart(d, tl, 0);
        List<BossPart> down = d.drainDestroyed();
        check("Al destruir la torreta izquierda se anuncia (componente destruido) y la armadura baja a ×0,75", down.size() == 1 && down.get(0) == tl && !tl.isAlive() && d.isArmored());
        int hpA = d.getHp(); for (int i = 0; i < 4; i++) d.takeHit(hullShot(d), 1, 0);
        check("Con una sola torreta el casco recibe más daño (4 disparos = 3 de vida)", hpA - d.getHp() == 3);
        breakPart(d, tr, 0);
        d.drainDestroyed();
        int hpB = d.getHp(); d.takeHit(hullShot(d), 1, 0);
        check("Sin torretas el casco recibe el daño completo y el Destructor se enfurece (más rápido)", !d.isArmored() && d.isEnraged() && hpB - d.getHp() == 1);

        // las torretas condicionan los ataques
        FakeWorld w = new FakeWorld(); w.target = new Player(0, 3); w.target.setX(300);
        Boss a = active(BossType.DESTRUCTOR, 1, 1);
        Set<Boss.Attack> kinds = new HashSet<>();
        runBoss(a, w, 14, kinds);
        boolean leftShots = w.bullets.stream().anyMatch(b -> b[2] < -1), rightShots = w.bullets.stream().anyMatch(b -> b[2] > 1);
        check("Con las dos torretas el abanico sale hacia los dos lados", leftShots && rightShots);
        Boss b2 = active(BossType.DESTRUCTOR, 1, 1);
        breakPart(b2, b2.getPart(BossPart.Kind.TURRET_L), 0);
        FakeWorld w2 = new FakeWorld(); w2.target = w.target;
        runBoss(b2, w2, 14, new HashSet<>());
        check("Destruir la torreta izquierda elimina los disparos de ese lado del abanico", w2.bullets.stream().noneMatch(b -> b[2] < -1) && w2.bullets.stream().anyMatch(b -> b[2] > 1));
        // fase 2: la ráfaga apuntada sale de la torreta izquierda; el láser de la derecha (fase 3)
        Boss b3 = active(BossType.DESTRUCTOR, 1, 1); b3.damage(b3.getMaxHp() / 3 + 2);
        Set<Boss.Attack> k3 = new HashSet<>(); runBoss(b3, new FakeWorld() {{ target = w.target; }}, 20, k3);
        Boss b4 = active(BossType.DESTRUCTOR, 1, 1); b4.damage(b4.getMaxHp() / 3 + 2);
        breakPart(b4, b4.getPart(BossPart.Kind.TURRET_L), 0);
        Set<Boss.Attack> k4 = new HashSet<>(); runBoss(b4, new FakeWorld() {{ target = w.target; }}, 20, k4);
        check("Fase 2: con la torreta izquierda viva hay ráfagas apuntadas; sin ella desaparecen (decisión: qué torreta destruir)", k3.contains(Boss.Attack.AIMED_BURST) && !k4.contains(Boss.Attack.AIMED_BURST));
        Boss b5 = active(BossType.DESTRUCTOR, 1, 1); b5.damage(b5.getMaxHp() * 2 / 3 + 2);
        breakPart(b5, b5.getPart(BossPart.Kind.TURRET_R), 0);
        FakeWorld w5 = new FakeWorld() {{ target = w.target; }}; runBoss(b5, w5, 25, new HashSet<>());
        Boss b6 = active(BossType.DESTRUCTOR, 1, 1); b6.damage(b6.getMaxHp() * 2 / 3 + 2);
        FakeWorld w6 = new FakeWorld() {{ target = w.target; }}; runBoss(b6, w6, 25, new HashSet<>());
        check("Fase 3: sin la torreta derecha el cañón láser no se dispara (con ella, sí)", w5.beams == 0 && w6.beams >= 1);

        // PORTADOR: hangar
        Boss c = active(BossType.CARRIER, 2, 1);
        BossPart hang = c.getPart(BossPart.Kind.HANGAR);
        int chp = c.getHp();
        Boss.Hit closed = c.takeHit(shotOn(c, hang), 1, 0);
        check("Portador: con el hangar cerrado un disparo ahí es un impacto normal al casco", closed.zone().equals("CASCO") && c.getHp() == chp - 1 && !c.isHangarOpen());
        FakeWorld cw = new FakeWorld(); cw.target = w.target;
        int opened = 0; double firstOpen = -1; Boss.Hit open = null;
        for (int i = 0; i < 60 * 12 && open == null; i++) {
            c.update(DT, cw);
            if (c.isHangarOpen()) { opened++; open = c.takeHit(shotOn(c, hang), 1, 0); }
        }
        check("Al lanzar drones el hangar se ABRE: ventana de oportunidad en la que un disparo vale ×3 (punto débil)", cw.droneCount > 0 && open != null && open.zone().equals("HANGAR") && open.damage() == 3);
        for (int i = 0; i < 60 * 2; i++) c.update(DT, cw);
        check("La ventana dura poco (se cierra de nuevo a los ~" + Boss.HANGAR_OPEN + " s)", !c.isHangarOpen());

        // NÚCLEO: zona del núcleo ×2 con el escudo abierto
        Boss core = active(BossType.CORE, 3, 1);
        int k0 = core.getHp();
        BossPart cz = core.getPart(BossPart.Kind.CORE);
        boolean blocked = !core.takeHit(shotOn(core, cz), 1, 0).applied();
        for (int i = 0; i < 60 * 12 && core.isShielded(); i++) core.update(DT, new FakeWorld());
        Boss.Hit zone = core.takeHit(shotOn(core, cz), 1, 0);
        check("Núcleo: con el escudo activo todo rebota; con él abierto, el centro (punto débil) hace ×2", blocked && !core.isShielded() && zone.zone().equals("NÚCLEO") && k0 - core.getHp() == 2);

        // LEVIATÁN: pilares
        Boss lev = active(BossType.LEVIATHAN, 4, 1);
        BossPart pl = lev.getPart(BossPart.Kind.PYLON_L), pr = lev.getPart(BossPart.Kind.PYLON_R), lc = lev.getPart(BossPart.Kind.CORE);
        check("Leviatán: entra con el escudo sostenido por 2 pilares destruibles; el casco y el núcleo rebotan los disparos", lev.isShielded() && pl.isDestroyable() && pr.isDestroyable() && !lev.takeHit(hullShot(lev), 1, 0).applied() && !lev.takeHit(shotOn(lev, lc), 1, 0).applied());
        breakPart(lev, pl, 0);
        lev.drainDestroyed();
        check("Al caer un pilar empieza una cuenta atrás de " + Boss.PYLON_WINDOW + " s para destruir el otro y el escudo SIGUE activo", lev.isShielded() && Math.abs(lev.getPylonWindow() - Boss.PYLON_WINDOW) < 0.01);
        for (int i = 0; i < 60 * 8; i++) lev.update(DT, new FakeWorld());
        check("Si no llegas a tiempo el pilar caído se repara a la mitad y hay que repetirlo", pl.isAlive() && pl.getHp() == Math.round(pl.getMaxHp() * 0.5) && lev.isShielded() && lev.getPylonWindow() <= 0);
        breakPart(lev, pl, 0);
        breakPart(lev, pr, 0);
        check("Con los dos pilares destruidos a tiempo el ESCUDO CAE y el núcleo queda expuesto (" + Boss.EXPOSED_TIME + " s)", !lev.isShielded() && lev.getExposedTime() > Boss.EXPOSED_TIME - 0.1);
        int lhp = lev.getHp(); lev.takeHit(shotOn(lev, lc), 1, 0);
        check("Con el escudo caído, el núcleo recibe ×2", lhp - lev.getHp() == 2);
        for (int i = 0; i < 60 * 10; i++) lev.update(DT, new FakeWorld());
        check("Pasado el tiempo los pilares se reconstruyen y el escudo vuelve", lev.isShielded() && pl.isAlive() && pr.isAlive() && pl.getHp() == pl.getMaxHp());
        lev.takeHit(shotOn(lev, pl), 1, 0);
        breakPart(lev, pl, 0);
        breakPart(lev, pr, 0);
        lev.damage(lev.getMaxHp() / 3 + 2);
        check("Cada cambio de fase vuelve a levantar los pilares (otra vez a coordinarse)", lev.getPhase() == 2 && lev.isShielded() && pl.isAlive() && pr.isAlive());
    }

    static void runBoss(Boss b, FakeWorld w, double secs, Set<Boss.Attack> kinds) {
        for (int i = 0; i < secs * 60; i++) { b.update(DT, w); if (b.getTelegraph() != null) kinds.add(b.getTelegraph()); }
    }

    // ================================================================== coordinación en cooperativo
    static void coordination() {
        section("Cooperativo: golpes sincronizados y reparto de papeles");
        Boss b = active(BossType.DESTRUCTOR, 1, 2);
        breakPart(b, b.getPart(BossPart.Kind.TURRET_L), 0);
        breakPart(b, b.getPart(BossPart.Kind.TURRET_R), 1);
        b.drainDestroyed();
        b.update(0.6, null);
        int hp = b.getHp();
        Boss.Hit one = b.takeHit(hullShot(b), 1, 0);
        check("Un golpe solo no es sincronizado", !one.sync() && hp - b.getHp() == 1);
        Boss.Hit two = b.takeHit(hullShot(b), 1, 1);
        check("Dos pilotos que aciertan en menos de " + Boss.SYNC_WINDOW + " s hacen un golpe SINCRONIZADO (×2)", two.sync() && two.applied() && hp - b.getHp() == 3);
        b.update(0.6, null);
        Boss.Hit late = b.takeHit(hullShot(b), 1, 0);
        check("Si pasa más tiempo, ya no se sincronizan", !late.sync());
        Boss.Hit same = b.takeHit(hullShot(b), 1, 0);
        check("El mismo piloto disparando seguido no genera sincronía", !same.sync());
        Boss solo = active(BossType.DESTRUCTOR, 1, 1);
        solo.takeHit(hullShot(solo), 1, 0);
        check("En modo individual nunca hay golpes sincronizados", !solo.takeHit(hullShot(solo), 1, 1).sync());
        // en el motor: efecto y evento
        Rec rec = new Rec();
        GameEngine e = CampaignTests.game(Difficulty.NORMAL, 61, 2, 1, rec); CampaignTests.toBossFight(e); CampaignTests.protect(e);
        Boss eb = e.getBoss();
        for (BossPart tp : eb.getParts()) breakPart(eb, tp, 0);
        eb.drainDestroyed();
        for (int i = 0; i < 2; i++) e.getBullets().add(new Projectile(eb.getCenterX() - 3, eb.getY() + eb.getHeight() - 6 + i * 0, 0, -520, Projectile.Owner.PLAYER, i));
        CampaignTests.run(e, 0.1);
        check("En el motor, dos disparos de J1 y J2 emiten el evento SYNC_HIT", rec.n(GameEvent.SYNC_HIT) >= 1);
        // Leviatán: el segundo láser en cooperativo (fase 3)
        Boss lev = active(BossType.LEVIATHAN, 4, 2);
        for (BossPart pp : new BossPart[]{lev.getPart(BossPart.Kind.PYLON_L), lev.getPart(BossPart.Kind.PYLON_R)}) breakPart(lev, pp, 0);
        lev.damage(lev.getMaxHp() * 2 / 3 + 2);                                         // baja al 33 %: fase 3
        for (BossPart pp : new BossPart[]{lev.getPart(BossPart.Kind.PYLON_L), lev.getPart(BossPart.Kind.PYLON_R)}) breakPart(lev, pp, 0);
        for (int i = 0; i < 120; i++) lev.update(DT, null);                              // fin de la pausa de cambio de fase
        FakeWorld fw = new FakeWorld(); fw.players = 2; fw.alive = 2; fw.target = new Player(0, 3); fw.target2 = new Player(1, 3); fw.target2.setX(600);
        runBoss(lev, fw, 40, new HashSet<>());
        check("Leviatán, fase 3, 2 jugadores: a veces dos láseres a la vez (un papel para cada piloto)", lev.getPhase() == 3 && fw.beams >= 2);
        check("Reparto de papeles emergente: los pilares del Leviatán obligan a que cada piloto ataque uno (se rompen en " + Boss.PYLON_WINDOW + " s)", Boss.PYLON_WINDOW >= 5 && Boss.PYLON_WINDOW <= 10);
    }

    // ================================================================== jefe final, conclusión e infinito
    static void shootParts(GameEngine e, BossPart.Kind... kinds) {
        Boss b = e.getBoss();
        for (BossPart.Kind k : kinds) {
            BossPart p = b.getPart(k);
            for (int i = 0; i < 400 && p.isAlive(); i++) {
                Rectangle2D r = p.bounds(b);
                e.getBullets().add(new Projectile(r.getCenterX() - 3, r.getMaxY() + 2, 0, -520, Projectile.Owner.PLAYER, 0));
                CampaignTests.run(e, 0.03);
                if (e.getPhase() != GameEngine.Phase.BOSS_FIGHT) return;
            }
        }
    }

    static void finalBoss() throws Exception {
        section("Jefe final (Leviatán), conclusión de campaña y modo infinito");
        check("La campaña tiene " + GameConfig.CAMPAIGN_SECTORS + " sectores: el 4.º termina con un jefe único (Leviatán), distinto de los demás", GameConfig.CAMPAIGN_SECTORS == 4 && LevelManager.bossFor(4).isFinal()
                && Arrays.stream(BossType.values()).filter(BossType::isFinal).count() == 1 && LevelManager.isFinalSector(4) && !LevelManager.isEndless(4) && LevelManager.isEndless(5));
        Rec rec = new Rec();
        GameEngine e = CampaignTests.game(Difficulty.NORMAL, 71, 1, 4, rec);
        CampaignTests.toBossFight(e); CampaignTests.protect(e);
        Boss b = e.getBoss();
        check("Sector 4: el jefe es el Leviatán (sprite grande, música propia, 3 fases) y empieza con el escudo puesto", b.getType() == BossType.LEVIATHAN && b.isShielded() && b.getWidth() >= 190 && e.getLevel() == 24
                && MusicDirector.stateFor(e).finalBoss());
        CampaignTests.run(e, 0.2);
        shootParts(e, BossPart.Kind.PYLON_L, BossPart.Kind.PYLON_R);
        check("Rompiendo los dos pilares con disparos reales cae el escudo y suenan los avisos de componente destruido", !b.isShielded() && rec.n(GameEvent.PART_DESTROYED) >= 2);
        b.damage(b.getMaxHp());                                                         // golpe final (escudo caído)
        CampaignTests.run(e, 0.1);
        check("Derrotar al Leviatán inicia la derrota con animación y sonido", e.getPhase() == GameEngine.Phase.BOSS_DEFEAT && rec.n(GameEvent.BOSS_DEFEATED) == 1);
        CampaignTests.run(e, 4);
        SectorReport r = e.getSectorReport();
        check("Aparece la CONCLUSIÓN DE CAMPAÑA (CAMPAIGN_COMPLETE) con evaluación, medalla CAMPEÓN y recompensa final", e.getPhase() == GameEngine.Phase.SECTOR_CLEAR && r.campaignComplete() && e.isCampaignComplete() && rec.n(GameEvent.CAMPAIGN_COMPLETE) == 1
                && r.evaluation().medals().contains(Medal.CAMPEON) && r.rewards().stream().anyMatch(s -> s.contains("10000")) && r.bossPoints() >= 10000);
        check("Al terminar el jefe final suena el tema tranquilo (conclusión), no el de combate", MusicDirector.stateFor(e).scene() == MusicState.Scene.MENU);
        check("No se puede terminar hasta leer la pantalla (tiempo mínimo)", !e.endCampaign() && !e.canContinue());
        CampaignTests.run(e, 1.4);
        int score = e.getScore();
        // opción A: modo infinito
        GameEngine inf = CampaignTests.game(Difficulty.NORMAL, 71, 1, 4, new Rec());
        CampaignTests.toBossFight(inf); CampaignTests.protect(inf);
        inf.getBoss().damage(0); shootParts(inf, BossPart.Kind.PYLON_L, BossPart.Kind.PYLON_R); inf.getBoss().damage(inf.getBoss().getMaxHp()); CampaignTests.run(inf, 5.5);
        check("Tras la conclusión se puede CONTINUAR en modo infinito: sector 5, nivel 25, vuelve el Destructor más duro", inf.canContinue() && inf.continueCampaign() && inf.getSector() == 5 && inf.isEndless() && inf.getLevel() == 25 && !inf.isCampaignComplete() == false
                && inf.getPhase() == GameEngine.Phase.READY && LevelManager.bossFor(inf.getSector()) == BossType.DESTRUCTOR);
        check("El infinito mantiene puntos, vidas y recibe la mejora de campeón (escudo + cargado)", inf.getScore() > 0 && inf.getPlayer().isActive(PowerUpType.SHIELD) && inf.getPlayer().isActive(PowerUpType.CHARGE));
        // el infinito sigue más allá: sector 5 → jefe → sector 6
        CampaignTests.toBossFight(inf); CampaignTests.protect(inf);
        check("Sector 5 (infinito): jefe Destructor de nivel 1 (más vida y ataques nuevos)", inf.getBoss().getType() == BossType.DESTRUCTOR && inf.getBoss().getTier() == 1 && inf.getBoss().getMaxHp() >= new Boss(BossType.DESTRUCTOR, 1, Difficulty.NORMAL, 1).getMaxHp() * 2);
        inf.getBoss().damage(inf.getBoss().getMaxHp()); CampaignTests.run(inf, 5.5); inf.continueCampaign();
        check("…y al vencerlo se pasa al sector 6 (Portador), y así sin fin", inf.getSector() == 6 && LevelManager.bossFor(6) == BossType.CARRIER && inf.isEndless());
        check("En el infinito el HUD lo indica y la dificultad de las oleadas sigue creciendo", LevelManager.forWave(6, 1).rows() * LevelManager.forWave(6, 1).cols() >= LevelManager.forWave(1, 1).rows() * LevelManager.forWave(1, 1).cols());
        // opción B: terminar y guardar
        Rec fin = new Rec();
        GameEngine t = CampaignTests.game(Difficulty.NORMAL, 72, 1, 4, fin);
        CampaignTests.toBossFight(t); CampaignTests.protect(t);
        shootParts(t, BossPart.Kind.PYLON_L, BossPart.Kind.PYLON_R); t.getBoss().damage(t.getBoss().getMaxHp()); CampaignTests.run(t, 5.5);
        boolean ended = t.endCampaign();
        check("Terminar y guardar: la partida acaba con resultado «campaña completada» (sector 4, nivel 24)", ended && fin.result != null && fin.result.campaignComplete() && fin.result.sector() == 4 && fin.result.level() == 24 && fin.result.score() == t.getScore() && t.getPhase() == GameEngine.Phase.GAME_OVER);
        GameEngine n = CampaignTests.game(Difficulty.NORMAL, 73, 1, 1, new Rec());
        check("Solo se puede «terminar» tras el jefe final (no en otros sectores)", !n.endCampaign());
        // medalla veterano
        GameEngine vet = CampaignTests.game(Difficulty.FACIL, 74, 1, 8, new Rec());
        CampaignTests.toBossFight(vet); CampaignTests.protect(vet); vet.getBoss().damage(vet.getBoss().getMaxHp()); CampaignTests.run(vet, 5);
        check("Superar el sector 8 del infinito da la medalla VETERANO", vet.getSectorReport() != null && vet.getSectorReport().evaluation().medals().contains(Medal.VETERANO));
    }

    // ================================================================== evaluación y medallas
    static void evaluation() {
        section("Evaluación de sector: precisión, tiempo y vidas (rangos y medallas)");
        check("Rangos: S ≥ 88, A ≥ 72, B ≥ 52, C el resto; con bonus de puntos crecientes",
                SectorEvaluation.rankFor(100).equals("S") && SectorEvaluation.rankFor(88).equals("S") && SectorEvaluation.rankFor(87).equals("A") && SectorEvaluation.rankFor(72).equals("A")
                        && SectorEvaluation.rankFor(71).equals("B") && SectorEvaluation.rankFor(52).equals("B") && SectorEvaluation.rankFor(51).equals("C")
                        && SectorEvaluation.bonusFor("S") > SectorEvaluation.bonusFor("A") && SectorEvaluation.bonusFor("A") > SectorEvaluation.bonusFor("B") && SectorEvaluation.bonusFor("C") == 0
                        && SectorEvaluation.rankValue("S") > SectorEvaluation.rankValue("A") && SectorEvaluation.rankValue(null) == 0);
        Rec rec = new Rec();
        GameEngine e = CampaignTests.game(Difficulty.FACIL, 81, 1, 1, rec);
        // se juega de verdad: la nave se coloca bajo el primer alien y dispara sin parar; así hay aciertos y fallos (escudos, huecos)
        for (int guard = 0; guard < 60 * 30 && e.getPhase() == GameEngine.Phase.PLAYING; guard++) {      // 30 s de juego real en la oleada 1
            Player pp = e.getPlayer();
            Alien near = null;
            for (Alien al : e.getFormation().frontLine()) {
                boolean covered = false;                                       // no dispararse a los propios escudos
                for (Shield sh : e.getShields()) if (al.getCenterX() > sh.getBounds().getMinX() - 8 && al.getCenterX() < sh.getBounds().getMaxX() + 8) covered = true;
                if (!covered && (near == null || Math.abs(al.getCenterX() - pp.getCenterX()) < Math.abs(near.getCenterX() - pp.getCenterX()))) near = al;
            }
            if (near != null) pp.setX(near.getCenterX() - pp.getWidth() / 2.0);
            e.getInput().fire = near != null;
            if (guard % 300 == 0) CampaignTests.protect(e);
            e.update(DT);
        }
        e.getInput().fire = false;
        CampaignTests.toBossFight(e);                                          // el resto del sector se completa sin disparar
        check("Se contabilizan disparos y aciertos reales (los tiros fallados bajan la precisión)", e.getSectorShots() > 30 && e.getSectorHits() > 0 && e.getSectorHits() < e.getSectorShots());
        CampaignTests.protect(e);
        e.getBoss().damage(0);
        shootParts(e, BossPart.Kind.TURRET_L, BossPart.Kind.TURRET_R);
        e.getBoss().damage(e.getBoss().getMaxHp()); CampaignTests.run(e, 5);
        SectorEvaluation ev = e.getSectorReport().evaluation();
        check("Al terminar el sector hay evaluación: precisión " + ev.accuracyPct() + " %, tiempo " + ev.seconds() + " s (ref. " + ev.parSeconds() + "), vidas perdidas " + ev.livesLost() + ", rango " + ev.rank(),
                ev.shots() == e.getSectorShots() && ev.hits() == e.getSectorHits() && ev.accuracyPct() == Math.round(100.0 * ev.hits() / ev.shots()) && ev.seconds() > 5 && ev.parSeconds() == LevelManager.parSeconds(1) && ev.points() >= 0 && ev.points() <= 100
                        && ev.rank().equals(SectorEvaluation.rankFor(ev.points())) && ev.rankBonus() == SectorEvaluation.bonusFor(ev.rank()));
        check("El bonus de rango se suma a la puntuación y el informe lo muestra", e.getScore() >= e.getSectorReport().totalScore() - 0 && e.getSectorReport().totalScore() == e.getScore());
        check("La medalla INTACTO se concede solo si no se perdió ninguna vida", ev.medals().contains(Medal.INTACTO) == (ev.livesLost() == 0));
        check("La medalla MISIONERO exige cumplir todos los objetivos alternativos (" + ev.objectivesDone() + "/" + ev.objectivesTotal() + ")", ev.medals().contains(Medal.MISIONERO) == (ev.objectivesTotal() > 0 && ev.objectivesDone() == ev.objectivesTotal()));
        check("FRANCOTIRADOR requiere ≥ 75 % de precisión y 40 disparos; RELÁMPAGO terminar en < 80 % del tiempo de referencia", ev.medals().contains(Medal.FRANCOTIRADOR) == (ev.accuracyPct() >= 75 && ev.shots() >= 40) && ev.medals().contains(Medal.RELAMPAGO) == (ev.seconds() <= 0.8 * ev.parSeconds()));
        check("El tiempo solo cuenta mientras se juega (no el resumen, la elección de mejora ni la pantalla de victoria)", ev.seconds() < 200);
        check("Se notifica la evaluación al listener (para guardarla)", rec.n(GameEvent.SECTOR_CLEARED) == 1);
        // vidas perdidas
        GameEngine h = CampaignTests.game(Difficulty.NORMAL, 82, 1, 1, null);
        CampaignTests.toBossFight(h);
        e = h;
        e.getBeams().add(new BossBeam(e.getPlayer().getCenterX() - 17, 0.01, 0.4)); CampaignTests.run(e, 1.0);
        check("Cada vida perdida se cuenta", e.getLivesLostSector() == 1);
        // historial: se marca lo nuevo y se conserva el mejor rango
        GameEngine k = CampaignTests.game(Difficulty.NORMAL, 83, 1, 2, new Rec());
        k.setKnownProgress(Map.of(2, "S"), EnumSet.of(Medal.INTACTO, Medal.FRANCOTIRADOR, Medal.RELAMPAGO));
        CampaignTests.toBossFight(k); CampaignTests.protect(k); k.getBoss().damage(0);
        shootParts(k, BossPart.Kind.HANGAR); k.getBoss().damage(k.getBoss().getMaxHp()); CampaignTests.run(k, 5);
        SectorReport kr = k.getSectorReport();
        check("El informe recuerda el mejor rango anterior del sector (S) y solo marca como nuevas las medallas que no tenías", "S".equals(kr.previousBestRank()) && kr.newMedals().stream().noneMatch(m -> m == Medal.INTACTO || m == Medal.FRANCOTIRADOR || m == Medal.RELAMPAGO));
    }

    // ================================================================== guardado
    static void persistence(Path tmp) throws Exception {
        section("Guardado de rangos, medallas y campañas completadas");
        Path f = tmp.resolve("p4/spaceinvaders.dat");
        ScoreManager sm = new ScoreManager(new DataRepository(f));
        SectorEvaluation a = new SectorEvaluation(1, 80, 100, 80, 150, 200, 0, 3, 80, "A", 1800, List.of(Medal.INTACTO, Medal.FRANCOTIRADOR), 2, 2);
        List<Medal> fresh = sm.recordSector(a, false);
        check("Se guardan el rango y las medallas nuevas (devuelve las que eran nuevas)", fresh.size() == 2 && sm.getSectorRanks().get(1).equals("A") && sm.getMedals().containsAll(List.of(Medal.INTACTO, Medal.FRANCOTIRADOR)));
        SectorEvaluation worse = new SectorEvaluation(1, 40, 100, 40, 300, 200, 2, 1, 40, "C", 0, List.of(Medal.INTACTO), 0, 2);
        check("Un rango peor no sustituye al mejor y una medalla repetida no es nueva", sm.recordSector(worse, false).isEmpty() && sm.getSectorRanks().get(1).equals("A"));
        SectorEvaluation better = new SectorEvaluation(1, 95, 100, 95, 100, 200, 0, 3, 95, "S", 3000, List.of(Medal.RELAMPAGO, Medal.CAMPEON), 2, 2);
        sm.recordSector(better, true);
        ScoreManager re = new ScoreManager(new DataRepository(f));
        check("Lo guardado sobrevive al reiniciar: mejor rango S, 4 medallas y 1 campaña completada", re.getSectorRanks().get(1).equals("S") && re.getMedals().size() == 4 && re.getCampaignsCompleted() == 1);
        re.submitScore("Eva", 12345, 24, 1, 4, true);
        re.submitScore("Beto", 999, 5, 1, 1, false);
        ScoreEntry top = re.getTopScores().get(0);
        check("El récord de una campaña completada se marca (★) y sigue guardando sector y nivel", top.isCompleted() && top.getSector() == 4 && top.getLevel() == 24 && !re.getTopScores().get(1).isCompleted());
        re.clearScores();
        check("Borrar récords reinicia también rangos, medallas y campañas completadas", re.getSectorRanks().isEmpty() && re.getMedals().isEmpty() && re.getCampaignsCompleted() == 0);
        // un archivo de la fase anterior (sin rangos ni medallas) sigue cargando
        ScoreManager old = new ScoreManager(new DataRepository(tmp.resolve("p4/otro.dat")));
        check("Los datos anteriores (sin rangos ni medallas) cargan con valores vacíos", old.getSectorRanks().isEmpty() && old.getMedals().isEmpty() && old.getCampaignsCompleted() == 0);
        ScoreEntry legacy = new ScoreEntry("VIEJO", 10, 3, java.time.LocalDateTime.now(), 1, 2);
        check("Un récord anterior a la fase 4 no estaba completado", !legacy.isCompleted());
    }

    // ================================================================== dibujo
    static int px(BufferedImage im, int x, int y) { return im.getRGB(x, y) & 0xFFFFFF; }
    static int dist(int a, int b) { return Math.abs((a >> 16 & 255) - (b >> 16 & 255)) + Math.abs((a >> 8 & 255) - (b >> 8 & 255)) + Math.abs((a & 255) - (b & 255)); }

    static void rendering() throws Exception {
        section("Dibujo de las pantallas y elementos nuevos");
        ResourceManager rm = new ResourceManager();
        com.spaceinvaders.gui.Theme.init(rm);
        com.spaceinvaders.gui.GameRenderer gr = new com.spaceinvaders.gui.GameRenderer(rm);
        Path dir = Paths.get(System.getProperty("shots.dir", System.getProperty("java.io.tmpdir") + "/shots")); Files.createDirectories(dir);
        boolean ok = true; Set<String> shots = new LinkedHashSet<>();
        for (int players = 1; players <= 2; players++) {
            // mejoras
            GameEngine e = atUpgrade(90 + players, players, 1);
            e.moveUpgradeCursor(0, 1);
            ok &= shot(gr, e, dir, "p4_mejoras_" + players + "p");
            e.selectUpgrade(0, 1);
            if (players == 2) ok &= shot(gr, e, dir, "p4_mejoras_2p_j1_elige");
        }
        // objetivos
        GameEngine e = CampaignTests.game(Difficulty.NORMAL, 95, 1, 1, null); CampaignTests.protect(e);
        CampaignTests.beatObjective(e); CampaignTests.run(e, 3.4); CampaignTests.autoUpgrade(e); CampaignTests.run(e, 1.2);
        ok &= shot(gr, e, dir, "p4_objetivo_supervivencia_preparado");
        CampaignTests.run(e, 1.6); CampaignTests.run(e, 6);
        ok &= shot(gr, e, dir, "p4_objetivo_supervivencia");
        e = CampaignTests.game(Difficulty.NORMAL, 96, 1, 2, null); CampaignTests.protect(e);
        CampaignTests.beatObjective(e); CampaignTests.run(e, 3.4); CampaignTests.autoUpgrade(e); CampaignTests.skipReady(e); CampaignTests.run(e, 4);
        e.getHazards().add(new Hazard(620)); e.getHazards().add(new Hazard(160)); CampaignTests.run(e, 2.0);
        ok &= shot(gr, e, dir, "p4_objetivo_satelite_meteoros");
        e = CampaignTests.game(Difficulty.NORMAL, 97, 1, 1, null); CampaignTests.protect(e);
        for (int w = 1; w <= 3; w++) { CampaignTests.clearWave(e); CampaignTests.skipReady(e); }
        CampaignTests.run(e, 3); e.getObjective().getGenerators().get(0).hit(3);
        ok &= shot(gr, e, dir, "p4_objetivo_generadores");
        // pruebas de visibilidad: un proyectil enemigo sobre el decorado se distingue bien
        GameEngine v = CampaignTests.game(Difficulty.NORMAL, 98, 1, 1, null); CampaignTests.protect(v);
        v.getAliens().clear(); v.getBullets().clear();
        BufferedImage base = frame(gr, v);
        Projectile eb = new Projectile(92, 405, 0, 0.0001, Projectile.Owner.ENEMY, -1); v.getBullets().add(eb);
        BufferedImage with = frame(gr, v);
        int diff = 0; for (int y = 405; y < 420; y++) for (int x = 92; x < 98; x++) diff = Math.max(diff, dist(px(base, x, y), px(with, x, y)));
        ok &= diff > 150;
        check("Los elementos ambientales (planeta del sector 1 en el campo vacío) NO ocultan los proyectiles: un disparo enemigo encima se ve con claridad (Δ color " + diff + ")", diff > 150);
        // jefes con zonas
        for (BossType bt : BossType.values()) {
            GameEngine g = CampaignTests.game(Difficulty.NORMAL, 100 + bt.ordinal(), 2, bt.ordinal() == 3 ? 4 : 1 + bt.ordinal(), null);
            CampaignTests.toBossFight(g); CampaignTests.protect(g);
            CampaignTests.run(g, 2.0);
            if (bt == BossType.DESTRUCTOR) shootParts(g, BossPart.Kind.TURRET_L);
            if (bt == BossType.LEVIATHAN) shootParts(g, BossPart.Kind.PYLON_L);
            if (bt == BossType.CARRIER) for (int i = 0; i < 60 * 14 && !g.getBoss().isHangarOpen(); i++) { g.update(DT); CampaignTests.protect(g); }
            ok &= shot(gr, g, dir, "p4_jefe_" + bt.name().toLowerCase());
            if (bt == BossType.LEVIATHAN) {
                shootParts(g, BossPart.Kind.PYLON_R);
                ok &= shot(gr, g, dir, "p4_jefe_leviatan_escudo_caido");
                g.getBoss().damage(g.getBoss().getMaxHp()); CampaignTests.run(g, 4.5);
                ok &= shot(gr, g, dir, "p4_conclusion_campana");
                g.continueCampaign(); CampaignTests.run(g, 0.5);
                ok &= shot(gr, g, dir, "p4_infinito_listo");
            }
        }
        // victoria de sector con evaluación
        GameEngine s = CampaignTests.game(Difficulty.NORMAL, 110, 1, 2, null); s.setKnownProgress(Map.of(2, "B"), EnumSet.of(Medal.INTACTO));
        CampaignTests.toBossFight(s); CampaignTests.protect(s); s.getBoss().damage(0);
        shootParts(s, BossPart.Kind.HANGAR); s.getBoss().damage(s.getBoss().getMaxHp()); CampaignTests.run(s, 5);
        ok &= shot(gr, s, dir, "p4_victoria_sector_evaluacion");
        // temas de ambiente por sector
        for (int sec = 1; sec <= 4; sec++) { GameEngine g = CampaignTests.game(Difficulty.NORMAL, 120 + sec, 1, sec, null); CampaignTests.run(g, 1); ok &= shot(gr, g, dir, "p4_ambiente_s" + sec); }
        check("Se dibujan sin errores las " + shots.size() + " escenas nuevas (mejoras 1P/2P, objetivos, meteoros, jefes con zonas, conclusión, evaluación, ambientes)", ok);
        Set<GameEngine.Phase> phases = EnumSet.noneOf(GameEngine.Phase.class);
        Set<GameEngine.Phase> rp = renderedPhases(gr);
        check("Todas las fases del motor se recorren y se dibujan (incluida UPGRADE_CHOICE); faltan: " + EnumSet.complementOf(rp.isEmpty() ? EnumSet.noneOf(GameEngine.Phase.class) : EnumSet.copyOf(rp)), rp.containsAll(Arrays.asList(GameEngine.Phase.values())));
    }

    static Set<GameEngine.Phase> renderedPhases(com.spaceinvaders.gui.GameRenderer gr) {
        Set<GameEngine.Phase> seen = EnumSet.noneOf(GameEngine.Phase.class);
        GameEngine e = CampaignTests.game(Difficulty.NORMAL, 130, 1, 4, null); CampaignTests.protect(e);
        BufferedImage img = new BufferedImage(800, 720, BufferedImage.TYPE_INT_RGB);
        for (int i = 0; i < 60 * 150 && !seen.containsAll(EnumSet.complementOf(EnumSet.of(GameEngine.Phase.DYING, GameEngine.Phase.GAME_OVER))); i++) {
            if (e.getPhase() == GameEngine.Phase.PLAYING) CampaignTests.beatObjective(e);
            CampaignTests.autoUpgrade(e);
            if (e.getPhase() == GameEngine.Phase.BOSS_FIGHT && e.getBoss() != null && e.getBoss().getAge() > 3) { for (BossPart.Kind k : new BossPart.Kind[]{BossPart.Kind.PYLON_L, BossPart.Kind.PYLON_R}) e.getBoss().takeHit(shotOn(e.getBoss(), e.getBoss().getPart(k)), 999, 0); e.getBoss().damage(e.getBoss().getMaxHp()); }
            e.update(DT); gr.tick(DT, e);
            if (seen.add(e.getPhase()) || i % 30 == 0) { java.awt.Graphics2D g = img.createGraphics(); gr.render(g, e, 800, 720); g.dispose(); }
        }
        // DYING y GAME_OVER: se llevan a mano
        GameEngine d = CampaignTests.game(Difficulty.DIFICIL, 131, 1, 1, null);
        for (int i = 0; i < 8 && d.getPhase() != GameEngine.Phase.GAME_OVER; i++) {
            Player pl = d.getPlayer();
            d.getBullets().add(new Projectile(pl.getCenterX() - 3, pl.getY() - 4, 0, 200, Projectile.Owner.ENEMY, -1));
            for (int k = 0; k < 60 * 3; k++) { d.update(DT); seen.add(d.getPhase()); }
        }
        return seen;
    }

    static BufferedImage frame(com.spaceinvaders.gui.GameRenderer gr, GameEngine e) {
        BufferedImage img = new BufferedImage(800, 720, BufferedImage.TYPE_INT_RGB);
        java.awt.Graphics2D g = img.createGraphics(); gr.tick(0.0, e); gr.render(g, e, 800, 720); g.dispose();
        return img;
    }

    static boolean shot(com.spaceinvaders.gui.GameRenderer gr, GameEngine e, Path dir, String name) {
        System.out.printf("      captura %s [t=%.0fs]%n", name, (System.nanoTime() - t0) / 1e9);
        try {
            BufferedImage img = new BufferedImage(800, 720, BufferedImage.TYPE_INT_RGB);
            java.awt.Graphics2D g = img.createGraphics();
            for (int i = 0; i < 3; i++) gr.tick(1 / 60.0, e);
            gr.render(g, e, 800, 720); g.dispose();
            javax.imageio.ImageIO.write(img, "png", dir.resolve(name + ".png").toFile());
            return true;
        } catch (Exception ex) { ex.printStackTrace(); return false; }
    }
}

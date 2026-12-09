package com.spaceinvaders.gui;

import com.spaceinvaders.config.GameConfig;
import com.spaceinvaders.entities.Boss;
import com.spaceinvaders.entities.BossType;
import com.spaceinvaders.entities.Player;
import com.spaceinvaders.entities.PowerUpType;
import com.spaceinvaders.game.GameEngine;
import com.spaceinvaders.managers.ResourceManager;

import java.awt.*;
import java.awt.image.BufferedImage;

/**
 * Cabecera (puntos, récord, sector/oleada, barra de progreso de campaña y pausa), barra de vida del jefe y barra
 * inferior por jugador (vidas, poderes con su tiempo/cargas y teclas). Las animaciones pequeñas se actualizan en
 * {@link #tick}, nunca al pintar. La barra de progreso y la de vida del jefe se dibujan con el valor EXACTO del
 * motor en cada fotograma (el rastro «fantasma» del daño es sólo un añadido visual).
 */
final class HudRenderer {
    private final ResourceManager res;
    private double clock, scorePop, progressGlow, lastProgress, ghostHp;
    private int lastScore;
    private Boss lastBoss;
    private final int[] lastLives = {-1, -1};
    private final double[] lifeFlash = new double[2];

    HudRenderer(ResourceManager res) { this.res = res; }

    /** Olvida todo el estado visual de la partida anterior (se llama al empezar o reiniciar una partida). */
    void reset() {
        scorePop = progressGlow = lastProgress = ghostHp = 0;
        lastScore = 0; lastBoss = null;
        lastLives[0] = lastLives[1] = -1;
        lifeFlash[0] = lifeFlash[1] = 0;
    }

    void tick(double dt, GameEngine e) {
        clock += dt;
        if (e.getScore() != lastScore) { scorePop = 1; lastScore = e.getScore(); }
        scorePop = Math.max(0, scorePop - dt * 4);
        double pr = e.getCampaignProgress();
        if (pr > lastProgress + 1e-9) progressGlow = 1;
        lastProgress = pr;
        progressGlow = Math.max(0, progressGlow - dt * 2.5);
        Boss b = e.getBoss();
        if (b != lastBoss) { lastBoss = b; ghostHp = b == null ? 0 : b.getMaxHp(); }
        if (b != null) ghostHp = Math.max(b.getHp(), ghostHp - dt * b.getMaxHp() * 0.22);
        for (Player p : e.getPlayers()) {
            int i = p.getIndex();
            if (lastLives[i] > p.getLives() && lastLives[i] >= 0) lifeFlash[i] = 1.0;
            lastLives[i] = p.getLives();
            lifeFlash[i] = Math.max(0, lifeFlash[i] - dt);
        }
    }

    void draw(Graphics2D g, GameEngine e, int w) {
        drawTop(g, e, w);
        drawBossBar(g, e, w);
        drawBottom(g, e, w);
    }

    private void drawTop(Graphics2D g, GameEngine e, int w) {
        g.setPaint(new GradientPaint(0, 0, new Color(0x0A0A25), 0, GameConfig.HUD_HEIGHT, new Color(0x10103A)));
        g.fillRect(0, 0, w, GameConfig.HUD_HEIGHT);
        g.setColor(Theme.alpha(Theme.CYAN, 140));
        g.fillRect(0, GameConfig.HUD_HEIGHT - 2, w, 2);
        Font small = Theme.font(11f), big = Theme.font(22f);
        boolean dbl = false;
        for (Player q : e.getPlayers()) if (q.hasWaveBuff(com.spaceinvaders.entities.UpgradeType.PUNTOS_DOBLES)) dbl = true;
        Theme.text(g, dbl ? "PUNTOS ×2" : "PUNTOS", 20, 20, small, dbl ? Theme.YELLOW : Theme.DIM);
        Graphics2D t = (Graphics2D) g.create();                          // el número «salta» al sumar puntos
        double s = 1 + 0.25 * scorePop;
        t.translate(20, 46); t.scale(s, s);
        Theme.text(t, String.format("%06d", e.getScore()), 0, 0, big, Theme.mix(Theme.GREEN, Color.WHITE, scorePop));
        t.dispose();
        boolean beat = e.getHighScoreAtStart() > 0 && e.getScore() > e.getHighScoreAtStart();
        Theme.textCenter(g, beat ? "¡NUEVO RÉCORD!" : "RÉCORD", 215, 20, small, beat && ((int) (clock * 3)) % 2 == 0 ? Theme.PINK : Theme.DIM);
        Theme.textCenter(g, String.format("%06d", e.getHighScoreDisplay()), 215, 46, big, Theme.YELLOW);
        drawCampaign(g, e);
        Theme.textRight(g, "NIVEL", 710, 20, small, Theme.DIM);
        Theme.textRight(g, String.valueOf(e.getLevel()), 710, 46, big, Theme.CYAN);
        Rectangle pb = GamePanelGeometry.PAUSE;                          // botón de pausa (clicable)
        g.setColor(Theme.alpha(Theme.CYAN, 90)); g.setStroke(new BasicStroke(2f));
        g.drawRoundRect(pb.x, pb.y, pb.width, pb.height, 8, 8);
        g.setColor(Theme.CYAN);
        g.fillRect(pb.x + 9, pb.y + 8, 4, 14);
        g.fillRect(pb.x + 17, pb.y + 8, 4, 14);
    }

    /** «SECTOR 2 · OLEADA 3 DE 5» y la barra de progreso hacia el jefe. */
    private void drawCampaign(Graphics2D g, GameEngine e) {
        boolean boss = e.isBossStage();
        String inf = e.isEndless() ? " · INFINITO" : "";
        String label = boss ? "SECTOR " + e.getSector() + inf + " · ¡JEFE!"
                : "SECTOR " + e.getSector() + inf + " · OLEADA " + e.getWave() + " DE " + GameConfig.WAVES_PER_SECTOR;
        Theme.textCenter(g, label, 430, 20, Theme.font(12f), boss ? Theme.RED : Theme.CYAN);
        int bx = 300, by = 28, bw = 270, bh = 16;
        double pr = e.getCampaignProgress();
        g.setColor(new Color(0x15163F)); g.fillRoundRect(bx, by, bw, bh, 6, 6);
        Color fill = boss ? Theme.RED : Theme.mix(Theme.GREEN, Theme.YELLOW, pr);
        int fw = (int) Math.round((bw - 4) * pr);
        if (fw > 0) {
            g.setColor(Theme.alpha(fill, 70 + (int) (110 * progressGlow))); g.fillRoundRect(bx + 2, by + 2, fw, bh - 4, 4, 4);
            g.setColor(fill); g.fillRoundRect(bx + 2, by + 2, fw, bh - 8, 4, 4);
            if (progressGlow > 0) { g.setColor(Theme.alpha(Color.WHITE, (int) (200 * progressGlow))); g.fillRect(bx + 2 + fw - 3, by + 2, 3, bh - 4); }
        }
        g.setColor(Theme.alpha(Theme.CYAN, 120)); g.setStroke(new BasicStroke(1.5f)); g.drawRoundRect(bx, by, bw, bh, 6, 6);
        int pct = (int) Math.floor(pr * 100 + 1e-9);
        Theme.textCenter(g, pct + " %", bx + bw / 2, by + 12, Theme.font(11f), Color.WHITE);
        boolean pulse = boss || pr >= 1.0;
        Theme.text(g, "JEFE", bx + bw + 8, by + 13, Theme.font(12f), pulse && ((int) (clock * 4)) % 2 == 0 ? Theme.YELLOW : Theme.RED);
    }

    /** Barra de vida destacada del jefe: nombre, fase, vida con rastro del daño y marcas en 66 % y 33 %. */
    private void drawBossBar(Graphics2D g, GameEngine e, int w) {
        Boss b = e.getBoss();
        GameEngine.Phase ph = e.getPhase();
        if (b == null || !(ph == GameEngine.Phase.BOSS_INTRO || ph == GameEngine.Phase.BOSS_FIGHT || ph == GameEngine.Phase.BOSS_DEFEAT)) return;
        int bx = 110, by = 74, bw = w - 220, bh = 16;
        Color c = new Color(b.getType().getRgb());
        g.setColor(Theme.alpha(new Color(0x05051A), 200)); g.fillRoundRect(bx - 12, by - 20, bw + 24, bh + 44, 10, 10);
        Theme.text(g, b.getName(), bx, by - 5, Theme.font(15f), c);
        String right = b.getType() == BossType.CORE && b.getState() == Boss.State.ACTIVE
                ? (b.isShielded() ? "ESCUDO ACTIVO" : "¡VULNERABLE!")
                : b.getType() == BossType.LEVIATHAN && b.getState() == Boss.State.ACTIVE ? "FASE " + b.getPhase() + "/3 · " + (b.isShielded() ? "ESCUDO: ROMPE LOS 2 PILARES" : "NÚCLEO EXPUESTO")
                : b.isArmored() ? "FASE " + b.getPhase() + "/3 · ARMADURA ×0,5 (DESTRUYE LAS TORRETAS)" : "FASE " + b.getPhase() + "/3";
        Color rc = b.isShielded() ? Theme.CYAN : b.isArmored() ? Theme.YELLOW : (b.getType() == BossType.CORE && b.getState() == Boss.State.ACTIVE && ((int) (clock * 4)) % 2 == 0 ? Theme.GREEN : Theme.TEXT);
        Theme.textRight(g, right, bx + bw, by - 5, Theme.font(13f), rc);
        double frac = ph == GameEngine.Phase.BOSS_INTRO ? b.getEnterProgress() : b.getHp() / (double) b.getMaxHp();
        double ghost = ph == GameEngine.Phase.BOSS_INTRO ? frac : ghostHp / b.getMaxHp();
        g.setColor(new Color(0x15163F)); g.fillRoundRect(bx, by, bw, bh, 6, 6);
        g.setColor(Theme.alpha(Color.WHITE, 150)); g.fillRoundRect(bx + 2, by + 2, (int) Math.round((bw - 4) * Math.max(frac, ghost)), bh - 4, 4, 4);
        Color bar = b.isShielded() ? Theme.CYAN : frac > 0.66 ? c : frac > 0.33 ? Theme.mix(c, Theme.YELLOW, 0.5) : Theme.mix(Theme.RED, Color.WHITE, 0.15 * Math.abs(Math.sin(clock * 6)));
        g.setColor(bar); g.fillRoundRect(bx + 2, by + 2, (int) Math.round((bw - 4) * frac), bh - 4, 4, 4);
        g.setColor(Theme.alpha(Color.BLACK, 160));                         // separadores de las 3 fases
        for (double m : new double[]{1 / 3.0, 2 / 3.0}) g.fillRect(bx + (int) (bw * m) - 1, by, 3, bh);
        g.setColor(Theme.alpha(c, 200)); g.setStroke(new BasicStroke(2f)); g.drawRoundRect(bx, by, bw, bh, 6, 6);
        if (ph == GameEngine.Phase.BOSS_FIGHT) Theme.textCenter(g, b.getHp() + " / " + b.getMaxHp(), bx + bw / 2, by + 12, Theme.font(11f), Color.WHITE);
    }

    private void drawBottom(Graphics2D g, GameEngine e, int w) {
        g.setColor(Theme.alpha(new Color(0x07071E), 235));
        g.fillRect(0, GameConfig.GROUND_Y + 6, w, GameConfig.HEIGHT - GameConfig.GROUND_Y - 6);
        for (Player p : e.getPlayers()) drawPlayerBlock(g, p, e, w, p.getIndex() == 0);
        Font small = Theme.font(11f);
        Theme.textCenter(g, e.getLevelConfig().name(), w / 2, 700, small, Theme.DIM);
        if (e.getPlayerCount() == 1) Theme.textRight(g, String.valueOf(e.getDifficulty()), w - 20, 700, small, Theme.DIM);
    }

    private static final int CHIP = 28, CHIP_STEP = 34;

    private void drawPlayerBlock(Graphics2D g, Player p, GameEngine e, int w, boolean left) {
        Color c = p.getIndex() == 0 ? Theme.P1 : Theme.P2;
        BufferedImage ship = res.getImage("/images/player" + (p.getIndex() + 1) + ".png");
        int sw = 27, sh = 18, step = 28;
        if (e.getPlayerCount() == 2) Theme.text(g, "J" + (p.getIndex() + 1), left ? 16 : w - 42, 703, Theme.font(15f), c);
        int firstX = left ? (e.getPlayerCount() == 2 ? 48 : 20) : w - 48 - sw;
        int dir = left ? 1 : -1;
        if (p.getLives() <= 0) {
            Theme.text(g, "ELIMINADO", left ? firstX : firstX - 70, 703, Theme.font(12f), Theme.alpha(Theme.RED, 150 + (int) (80 * Math.sin(clock * 5))));
        }
        for (int i = 0; i < p.getLives(); i++) {
            int x = firstX + dir * i * step;
            if (p.getLives() == 1) {                                       // última vida: late en rojo
                g.setColor(Theme.alpha(Theme.RED, (int) (70 + 60 * Math.sin(clock * 8))));
                g.fillRoundRect(x - 3, 684, sw + 6, sh + 6, 6, 6);
            }
            g.drawImage(ship, x, 687, sw, sh, null);
        }
        if (lifeFlash[p.getIndex()] > 0) {                                 // marcador de la vida recién perdida
            int x = firstX + dir * p.getLives() * step;
            g.setColor(Theme.alpha(Theme.RED, (int) (255 * lifeFlash[p.getIndex()])));
            g.setStroke(new BasicStroke(3f));
            g.drawLine(x + 4, 690, x + sw - 4, 687 + sh - 3); g.drawLine(x + sw - 4, 690, x + 4, 687 + sh - 3);
        }
        // poderes: icono + barra de tiempo (o cargas) + tecla
        int right = left ? firstX + 5 * step + 8 : firstX - 5 * step - 8 + sw;
        int slot = 0;
        for (PowerUpType t : PowerUpType.values()) {
            boolean timed = t.isTimed() && p.isActive(t);
            boolean bomb = t == PowerUpType.BOMB && p.getBombs() > 0;
            if (!timed && !bomb) continue;
            int chipX = left ? right + slot * CHIP_STEP : right - CHIP - slot * CHIP_STEP;
            slot++;
            double rem = timed ? p.getRemaining(t) : 0;
            boolean blink = timed && rem < 2.5 && ((int) (rem * 8)) % 2 == 0;
            Composite old = g.getComposite();
            if (blink) g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.35f));
            g.drawImage(res.getImage(t.getSpritePath()), chipX, 680, CHIP, CHIP, null);
            g.setComposite(old);
            g.setColor(new Color(0x15163F)); g.fillRect(chipX, 714, CHIP, 4);
            g.setColor(new Color(t.getRgb()));
            if (timed) g.fillRect(chipX, 714, (int) Math.round(CHIP * rem / t.getDuration()), 4);
            else g.fillRect(chipX, 714, (int) Math.round(CHIP * p.getBombs() / (double) p.getMaxBombs()), 4);
            Font f9 = Theme.font(10f);
            switch (t) {
                case SHIELD -> Theme.text(g, "×" + p.getShieldCharges(), chipX + 16, 706, f9, Color.WHITE);
                case BOMB -> Theme.text(g, "×" + p.getBombs(), chipX + 16, 706, f9, Color.WHITE);
                case DASH -> {
                    if (p.getDashCooldown() > 0) {                                   // recarga: se oscurece y cuenta atrás
                        g.setColor(Theme.alpha(Color.BLACK, 165));
                        g.fillRect(chipX, 680, CHIP, (int) Math.ceil(CHIP * p.getDashCooldown() / com.spaceinvaders.entities.Player.DASH_COOLDOWN));
                        Theme.textCenter(g, String.format("%.1f", p.getDashCooldown()), chipX + CHIP / 2, 699, Theme.font(10f), Color.WHITE);
                    }
                }
                case CHARGE -> {
                    if (p.isCharging()) { g.setColor(Theme.alpha(Color.WHITE, 220)); g.fillRect(chipX, 680, (int) Math.round(CHIP * p.getCharge()), 3); }
                }
                default -> { }
            }
            Controls.Ability ab = t == PowerUpType.CHARGE ? Controls.Ability.CHARGE : t == PowerUpType.BOMB ? Controls.Ability.BOMB : t == PowerUpType.DASH ? Controls.Ability.DASH : null;
            if (ab != null) {                                                       // tecla de la habilidad
                String k = Controls.key(e.getPlayerCount(), p.getIndex(), ab);
                g.setColor(Theme.alpha(new Color(0x05051A), 220)); g.fillRoundRect(chipX - 2, 680, 12, 13, 3, 3);
                Theme.textCenter(g, k, chipX + 4, 690, Theme.font(10f), Color.WHITE);
            }
        }
    }
}

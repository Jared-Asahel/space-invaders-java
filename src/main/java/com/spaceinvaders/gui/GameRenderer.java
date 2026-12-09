package com.spaceinvaders.gui;

import com.spaceinvaders.config.GameConfig;
import com.spaceinvaders.entities.*;
import com.spaceinvaders.game.GameEngine;
import com.spaceinvaders.game.SectorReport;
import com.spaceinvaders.game.WaveSummary;
import com.spaceinvaders.managers.EffectsManager;
import com.spaceinvaders.managers.ResourceManager;

import java.awt.*;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.ConvolveOp;
import java.awt.image.Kernel;
import java.awt.image.RescaleOp;
import java.util.Arrays;
import java.util.HashMap;
import java.util.Map;

/**
 * Dibuja el estado de {@link GameEngine} con Java2D. NO avanza la lógica: {@link #tick(double, GameEngine)}
 * sólo anima elementos puramente visuales (fondo, parpadeos, HUD) y {@link #render} pinta el estado actual.
 * Los sprites se dibujan sin suavizado (pixel art) y con brillos pre-calculados que se reutilizan.
 */
public class GameRenderer {
    private final ResourceManager res;
    private final SpaceBackground background = new SpaceBackground(5, 130);
    private final HudRenderer hud;
    private final FieldRenderer field = new FieldRenderer();
    private final Map<String, BufferedImage> glowCache = new HashMap<>();
    private final Map<String, BufferedImage> flashCache = new HashMap<>();
    private double clock;

    public GameRenderer(ResourceManager res) { this.res = res; this.hud = new HudRenderer(res); }

    /** Avanza animaciones visuales (estrellas, parpadeos, números del HUD). No toca la lógica del juego. */
    public void tick(double dt, GameEngine e) { clock += dt; background.update(dt); field.tick(dt); hud.tick(dt, e); }

    /** Olvida el estado visual de la partida anterior (barras, rastros de daño, parpadeos). */
    public void reset() { hud.reset(); }

    public void render(Graphics2D g, GameEngine e, int w, int h) {
        Theme.hints(g);
        background.paint(g, w, h, new Color(e.getLevelConfig().tintRgb()));
        field.drawAmbient(g, e, clock);                  // decorado muy tenue: queda por debajo de todo y no oculta proyectiles

        Graphics2D f = (Graphics2D) g.create();
        EffectsManager fx = e.getEffects();
        f.translate(Math.round(fx.getShakeX()), Math.round(fx.getShakeY()));
        drawShields(f, e);
        field.drawObjectives(f, e, clock);
        drawAliens(f, e);
        drawUfo(f, e);
        drawDrones(f, e);
        drawBoss(f, e);
        field.drawBossParts(f, e, clock);
        drawBeams(f, e);
        drawPickups(f, e);
        drawPlayers(f, e);
        drawBullets(f, e);
        drawEffects(f, fx);
        f.dispose();

        g.setColor(Theme.GREEN);
        g.fillRect(0, GameConfig.GROUND_Y, w, 2);
        g.setColor(Theme.alpha(Theme.GREEN, 40));
        g.fillRect(0, GameConfig.GROUND_Y + 2, w, 4);
        hud.draw(g, e, w);
        field.drawObjectiveBanner(g, e, w, clock);
        drawOverlay(g, e, w);
        if (fx.getFlashAlpha() > 0) {
            g.setColor(Theme.alpha(new Color(fx.getFlashRgb()), (int) (fx.getFlashAlpha() * 255)));
            g.fillRect(0, 0, w, h);
        }
    }

    // ------------------------------------------------------------------ utilidades de sprites
    private BufferedImage glow(String path, int rgb) {
        return glowCache.computeIfAbsent(path + "#" + rgb, k -> makeGlow(res.getImage(path), rgb));
    }

    private static final int GLOW_PAD = 9;

    private static BufferedImage makeGlow(BufferedImage src, int rgb) {
        BufferedImage big = new BufferedImage(src.getWidth() + 2 * GLOW_PAD, src.getHeight() + 2 * GLOW_PAD, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = big.createGraphics();
        g.drawImage(src, GLOW_PAD, GLOW_PAD, null);
        g.setComposite(AlphaComposite.SrcIn);
        g.setColor(new Color(rgb));
        g.fillRect(0, 0, big.getWidth(), big.getHeight());
        g.dispose();
        int n = 7;
        float[] k = new float[n * n];
        Arrays.fill(k, 1f / (n * n));
        return new ConvolveOp(new Kernel(n, n, k), ConvolveOp.EDGE_NO_OP, null).filter(big, null);
    }

    private void drawGlow(Graphics2D g, String path, int rgb, int x, int y, float alpha) {
        Composite old = g.getComposite();
        g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, Math.max(0f, Math.min(1f, alpha))));
        g.drawImage(glow(path, rgb), x - GLOW_PAD, y - GLOW_PAD, null);
        g.setComposite(old);
    }

    private static BufferedImage brighten(BufferedImage src) {
        BufferedImage argb = new BufferedImage(src.getWidth(), src.getHeight(), BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = argb.createGraphics(); g.drawImage(src, 0, 0, null); g.dispose();
        return new RescaleOp(new float[]{1, 1, 1, 1}, new float[]{130, 130, 130, 0}, null).filter(argb, null);
    }

    private static int alienColor(Alien a) {
        return switch (a.getType()) {
            case SQUID -> 0x37E8FF; case CRAB -> 0xFFD93D; case OCTOPUS -> 0xFF4FD8;
            case ARMORED -> a.getHp() < a.getType().getHp() ? 0xFF8A2B : 0x9B5CFF;
        };
    }

    // ------------------------------------------------------------------ entidades
    private void drawShields(Graphics2D g, GameEngine e) {
        for (Shield s : e.getShields()) {
            for (int r = 0; r < Shield.ROWS; r++) {
                for (int c = 0; c < Shield.COLS; c++) {
                    int hp = s.getCellHp(r, c);
                    if (hp <= 0) continue;
                    Rectangle2D.Double cell = s.cellBounds(r, c);
                    Color col = hp == 3 ? new Color(0x39FF88) : hp == 2 ? new Color(0xC8F03C) : new Color(0xFF8A3C);
                    g.setColor(col);
                    g.fillRect((int) cell.x, (int) cell.y, Shield.CELL, Shield.CELL);
                    if (r == 0 || s.getCellHp(r - 1, c) <= 0) { g.setColor(Theme.mix(col, Color.WHITE, 0.45)); g.fillRect((int) cell.x, (int) cell.y, Shield.CELL, 2); }
                    else if (r == Shield.ROWS - 1 || s.getCellHp(r + 1, c) <= 0) { g.setColor(Theme.mix(col, Color.BLACK, 0.4)); g.fillRect((int) cell.x, (int) cell.y + Shield.CELL - 2, Shield.CELL, 2); }
                }
            }
        }
    }

    private void drawAliens(Graphics2D g, GameEngine e) {
        int frame = e.getFormation().getFrame();
        for (Alien a : e.getAliens()) {
            String path = a.getSpriteName(frame);
            int bob = (int) Math.round(Math.sin(clock * 3.0 + a.getColumn() * 0.6) * 2);   // vaivén suave de la formación
            int x = (int) a.getX(), y = (int) a.getY() + bob;
            drawGlow(g, path, alienColor(a), x, y, 0.55f);
            BufferedImage img = a.getFlash() > 0 ? flashCache.computeIfAbsent(path, k -> brighten(res.getImage(k))) : res.getImage(path);
            g.drawImage(img, x, y, null);
        }
    }

    private void drawUfo(Graphics2D g, GameEngine e) {
        Ufo u = e.getUfo();
        if (u == null) return;
        int x = (int) u.getX(), y = (int) u.getY() + (int) Math.round(Math.sin(clock * 9) * 2);
        drawGlow(g, "/images/ufo.png", 0xFF4F6D, x, y, 0.6f + 0.25f * (float) Math.sin(clock * 12));
        g.drawImage(res.getImage("/images/ufo.png"), x, y, null);
        for (int i = 0; i < 5; i++) {                                  // luces parpadeantes de la cúpula
            boolean on = ((int) (clock * 8) + i) % 3 == 0;
            g.setColor(on ? new Color(0xFFFFFF) : new Color(0xFFE14D));
            g.fillRect(x + 9 + i * 7, y + 9, 3, 3);
        }
    }

    private void drawPickups(Graphics2D g, GameEngine e) {
        for (PowerUp pu : e.getPickups()) {
            PowerUpType t = pu.getType();
            int x = (int) pu.getX() + (int) Math.round(Math.sin(pu.getAge() * 4) * 4), y = (int) pu.getY();
            double pulse = 0.5 + 0.5 * Math.sin(pu.getAge() * 7);
            drawGlow(g, t.getSpritePath(), t.getRgb(), x, y, (float) (0.6 + 0.4 * pulse));
            g.setColor(Theme.alpha(new Color(t.getRgb()), (int) (90 * (1 - pulse))));
            g.setStroke(new BasicStroke(2f));
            int r = (int) (22 + 10 * pulse);
            g.drawOval(x + PowerUp.SIZE / 2 - r, y + PowerUp.SIZE / 2 - r, 2 * r, 2 * r);
            g.drawImage(res.getImage(t.getSpritePath()), x, y, null);
        }
    }

    private void drawPlayers(Graphics2D g, GameEngine e) {
        for (Player p : e.getPlayers()) {
            if (!p.isActive()) continue;
            if (p.isInvulnerable() && !p.hasShield() && ((int) (p.getInvulnerableTime() * 14)) % 2 == 0) continue;   // parpadeo tras el daño
            int px = (int) p.getX(), py = (int) p.getY(), idx = p.getIndex();
            String path = "/images/player" + (idx + 1) + ".png";
            int base = idx == 0 ? 0x2BD9FF : 0xFF4FD8;
            // motores: llama más larga al moverse y parpadeo continuo
            double thrust = Math.abs(p.getMoveDirection()) > 0 ? 1.0 : 0.45;
            drawFlame(g, px, py, idx, thrust, clock);
            if (p.isDashing()) {                                        // estela de la esquiva: copias que se desvanecen
                for (int k = 3; k >= 1; k--) {
                    Composite old = g.getComposite();
                    g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.16f * (4 - k)));
                    drawGlow(g, path, 0x9B5CFF, (int) (px - p.getDashDirection() * k * 15), py, 0.9f);
                    g.drawImage(res.getImage(path), (int) (px - p.getDashDirection() * k * 15), py, null);
                    g.setComposite(old);
                }
            }
            // brillo de la nave; cambia de color con las habilidades de disparo activas
            int glowRgb = p.isActive(PowerUpType.TRIPLE) ? 0xFF4FD8 : p.isActive(PowerUpType.RAPID) ? 0xFFD93D : base;
            boolean boosted = glowRgb != base;
            drawGlow(g, path, glowRgb, px, py, boosted ? (float) (0.8 + 0.2 * Math.sin(clock * 14)) : 0.5f);
            g.drawImage(res.getImage(path), px, py, null);
            if (p.getMuzzle() > 0) {                                   // destello del cañón al disparar
                g.setColor(Theme.alpha(Color.WHITE, (int) (255 * p.getMuzzle() / 0.09)));
                g.fillRect(px + 21 - 3, py - 8, 9, 9);
                g.setColor(Theme.alpha(new Color(glowRgb), 120)); g.fillOval(px + 22 - 12, py - 14, 24, 20);
            }
            if (p.hasShield()) drawShieldBubble(g, p);
            if (p.isCharging()) drawChargeOrb(g, p);
        }
    }

    /** Esfera de carga sobre el cañón: crece con la carga y late cuando está lista para soltarse. */
    private void drawChargeOrb(Graphics2D g, Player p) {
        double c = p.getCharge();
        boolean ready = c >= 1.0;
        double r = 4 + 15 * c + (ready ? 2 * Math.sin(clock * 30) : 0);
        int cx = (int) p.getCenterX(), cy = (int) p.getY() - 6;
        g.setColor(Theme.alpha(new Color(0x4DE1FF), (int) (60 + 70 * c))); g.fillOval((int) (cx - r - 6), (int) (cy - r - 6), (int) (2 * r + 12), (int) (2 * r + 12));
        g.setColor(Theme.mix(new Color(0x4DE1FF), Color.WHITE, c)); g.fillOval((int) (cx - r), (int) (cy - r), (int) (2 * r), (int) (2 * r));
        g.setStroke(new BasicStroke(2f)); g.setColor(Theme.alpha(Color.WHITE, 200));
        double a = clock * 9;
        g.drawOval((int) (cx - r - 5), (int) (cy - r - 5), (int) (2 * r + 10), (int) (2 * r + 10));
        g.fillRect((int) (cx + Math.cos(a) * (r + 5)) - 2, (int) (cy + Math.sin(a) * (r + 5)) - 2, 4, 4);
        if (ready) Theme.textCenter(g, "¡SUELTA!", cx, cy - (int) r - 12, Theme.font(11f), Theme.YELLOW);
    }

    /** Llamas de los motores (una para la nave 1, dos para la nave 2); más largas con más empuje. */
    static void drawFlame(Graphics2D g, int px, int py, int idx, double thrust, double clock) {
        int flame = (int) (5 + 9 * thrust + 4 * Math.abs(Math.sin(clock * 40 + idx)));
        int[] spots = idx == 0 ? new int[]{18} : new int[]{6, 33};
        int fw = idx == 0 ? 9 : 6;
        for (int sx : spots) {
            g.setColor(Theme.alpha(new Color(0xFF8A2B), 150)); g.fillRect(px + sx - 3, py + 24, fw + 6, flame);
            g.setColor(new Color(0xFF8A2B)); g.fillRect(px + sx, py + 24, fw, flame);
            g.setColor(new Color(0xFFE14D)); g.fillRect(px + sx + 1, py + 24, fw - 2, Math.max(3, flame - 4));
            g.setColor(Color.WHITE); g.fillRect(px + sx + fw / 2 - 1, py + 24, 3, Math.max(3, flame / 2 - 1));
        }
    }

    private void drawShieldBubble(Graphics2D g, Player p) {
        double left = p.getRemaining(PowerUpType.SHIELD);
        boolean blink = left < 2.5 && ((int) (left * 10)) % 2 == 0;
        if (blink) return;                                              // parpadea al agotarse
        int cx = (int) p.getCenterX(), cy = (int) p.getY() + 15;
        g.setColor(Theme.alpha(Theme.CYAN, 38)); g.fillOval(cx - 34, cy - 30, 68, 60);
        g.setStroke(new BasicStroke(2.5f));
        for (int i = 0; i < p.getShieldCharges(); i++) {
            g.setColor(Theme.alpha(Theme.CYAN, 190 - i * 50));
            int r = 31 + i * 3;
            g.drawOval(cx - r - 3, cy - r + 1, 2 * r + 6, 2 * r - 2);
        }
        double a = clock * 3;                                           // reflejo giratorio
        g.setColor(Theme.alpha(Color.WHITE, 170));
        g.fillRect((int) (cx + Math.cos(a) * 30) - 2, (int) (cy + Math.sin(a) * 27) - 2, 4, 4);
    }

    private void drawBullets(Graphics2D g, GameEngine e) {
        for (Projectile b : e.getBullets()) {
            int x = (int) b.getX(), y = (int) b.getY();
            if (b.getOwner() == Projectile.Owner.PLAYER && b.isPiercing()) {          // disparo cargado: rayo ancho con estela larga
                double ch = b.getCharge();
                Color c = Theme.mix(new Color(0x4DE1FF), Color.WHITE, 0.3 + 0.4 * ch);
                for (int i = 1; i <= 5; i++) { g.setColor(Theme.alpha(c, 70 - i * 11)); g.fillRoundRect(x + i, y + b.getHeight() + (i - 1) * 9, b.getWidth() - 2 * i, 10, 6, 6); }
                g.setColor(Theme.alpha(c, 70)); g.fillRoundRect(x - 6, y - 6, b.getWidth() + 12, b.getHeight() + 12, 14, 14);
                g.setColor(c); g.fillRoundRect(x, y, b.getWidth(), b.getHeight(), 10, 10);
                g.setColor(Color.WHITE); g.fillRoundRect(x + b.getWidth() / 2 - 3, y + 2, 6, b.getHeight() - 4, 4, 4);
            } else if (b.getOwner() == Projectile.Owner.PLAYER) {
                Color c = b.getOwnerId() == 1 ? Theme.P2 : Theme.P1;
                g.setColor(Theme.alpha(c, 55)); g.fillRoundRect(x - 3, y - 3, b.getWidth() + 6, b.getHeight() + 6, 6, 6);
                g.setColor(Theme.alpha(c, 110)); g.fillRect(x + 1, y + b.getHeight(), 4, 6);        // estela
                g.setColor(Theme.alpha(c, 60)); g.fillRect(x + 1, y + b.getHeight() + 6, 4, 6);
                g.setColor(c); g.fillRect(x, y + 3, b.getWidth(), b.getHeight() - 3);
                g.setColor(Color.WHITE); g.fillRect(x + 2, y, 2, b.getHeight());
            } else {
                int flip = ((int) (b.getAge() * 14)) % 2 == 0 ? 0 : 3;
                g.setColor(Theme.alpha(new Color(0xFF6B35), 45)); g.fillRoundRect(x - 3, y - 2, 12, 19, 8, 8);
                for (int i = 0; i < 5; i++) {
                    int off = (i % 2 == 0) ? flip : 3 - flip;
                    g.setColor(i < 2 ? new Color(0xFFE14D) : new Color(0xFF7A2B));
                    g.fillRect(x + off - 0, y + i * 3, 3, 3);
                }
            }
        }
    }

    private void drawEffects(Graphics2D g, EffectsManager fx) {
        for (EffectsManager.Ring r : fx.getRings()) {
            double t = r.age / r.duration, radius = r.maxRadius * (1 - (1 - t) * (1 - t));
            g.setColor(Theme.alpha(new Color(r.rgb), (int) (230 * (1 - t))));
            g.setStroke(new BasicStroke(r.width * (float) (1 - 0.5 * t)));
            g.drawOval((int) (r.x - radius), (int) (r.y - radius), (int) (2 * radius), (int) (2 * radius));
        }
        for (EffectsManager.Particle p : fx.getParticles()) {
            int a = (int) (255 * Math.max(0, p.life / p.maxLife));
            g.setColor(Theme.alpha(new Color(p.rgb), a));
            int s = p.size >= 3 ? 3 : 2;
            g.fillRect(((int) p.x / 3) * 3, ((int) p.y / 3) * 3, s + 1, s + 1);       // alineadas a la cuadrícula del pixel art
        }
        for (EffectsManager.FloatingText t : fx.getTexts()) {
            Font f = Theme.font(t.size);
            int a = (int) (255 * Math.min(1, t.life / (t.maxLife * 0.5)));
            Theme.textCenter(g, t.text, (int) t.x + 1, (int) t.y + 1, f, Theme.alpha(new Color(0x05051A), a));
            Theme.textCenter(g, t.text, (int) t.x, (int) t.y, f, Theme.alpha(new Color(t.rgb), a));
        }
    }

    // ------------------------------------------------------------------ jefes, drones y láseres
    private void drawDrones(Graphics2D g, GameEngine e) {
        for (Drone d : e.getDrones()) {
            if (!d.isActive()) continue;
            String path = "/images/drone_" + (((int) (d.getAge() * 10)) % 2 + 1) + ".png";
            int x = (int) d.getX(), y = (int) d.getY();
            drawGlow(g, path, 0xFF8A2B, x, y, 0.7f);
            g.drawImage(res.getImage(path), x, y, null);
        }
    }

    private void drawBoss(Graphics2D g, GameEngine e) {
        Boss b = e.getBoss();
        if (b == null) return;
        GameEngine.Phase ph = e.getPhase();
        String path = b.getType().getSpritePath(b.getFrame());
        int x = (int) b.getX(), y = (int) b.getY();
        int rgb = b.getType().getRgb();
        if (ph == GameEngine.Phase.BOSS_DEFEAT) {                           // se sacude y parpadea mientras explota
            x += (int) Math.round(Math.sin(clock * 90) * 4); y += (int) Math.round(Math.cos(clock * 77) * 3);
            if (((int) (clock * 18)) % 3 == 0) return;
        }
        float tel = b.getTelegraph() != null ? (float) b.getTelegraphProgress() : 0f;
        drawGlow(g, path, tel > 0 ? 0xFF3B3B : rgb, x, y, 0.55f + 0.45f * tel);
        BufferedImage img = b.getHitFlash() > 0 ? flashCache.computeIfAbsent(path, k -> brighten(res.getImage(k))) : res.getImage(path);
        Composite old = g.getComposite();
        if (b.isInTransition() && ((int) (clock * 16)) % 2 == 0) g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, 0.45f));
        g.drawImage(img, x, y, null);
        g.setComposite(old);
        if (b.getState() == Boss.State.ACTIVE) { drawTelegraph(g, b); if (b.isShielded()) drawCoreShield(g, b); }
        if (b.isEntering()) {                                               // estela de fuego al descender
            g.setColor(Theme.alpha(new Color(0xFF8A2B), 130));
            g.fillRect(x + b.getWidth() / 2 - 24, Math.max(0, y - 40), 48, 40);
        }
    }

    /** Señal visual previa a cada ataque: el jefe se tiñe de rojo y muestra, según el ataque, de dónde saldrá. */
    private void drawTelegraph(Graphics2D g, Boss b) {
        Boss.Attack a = b.getTelegraph();
        if (a == null) return;
        double k = b.getTelegraphProgress();
        int cx = (int) (b.getX() + b.getWidth() / 2.0), my = (int) (b.getY() + b.getHeight() * 0.8);
        boolean blink = ((int) (clock * (8 + 12 * k))) % 2 == 0;
        switch (a) {
            case FAN, AIMED_BURST, AIMED_TRIO, BEAM -> {                       // carga de cañón: círculo que crece en la boca
                double r = 4 + 20 * k;
                g.setColor(Theme.alpha(new Color(a == Boss.Attack.BEAM ? 0xFFFFFF : 0xFF5A3C), 90 + (int) (110 * k)));
                g.fillOval((int) (cx - r), (int) (my - r), (int) (2 * r), (int) (2 * r));
                g.setColor(Color.WHITE); g.fillOval(cx - 3, my - 3, 6, 6);
            }
            case DRONES, SWARM -> {                                             // compuertas del hangar que se iluminan
                g.setColor(Theme.alpha(new Color(0xFFE14D), 70 + (int) (150 * k)));
                g.fillRect(cx - 52, (int) (b.getY() + b.getHeight() * 0.62), 104, 14);
            }
            case RING -> {                                                      // el núcleo se contrae y emite un pulso
                double r = 20 + 60 * (1 - k);
                g.setStroke(new BasicStroke(3f)); g.setColor(Theme.alpha(new Color(0xFFFFFF), 80 + (int) (150 * k)));
                int cy = (int) b.getCenterY();
                g.drawOval((int) (cx - r), (int) (cy - r), (int) (2 * r), (int) (2 * r));
            }
        }
        if (blink) {                                                            // triángulo de peligro sobre el jefe
            int ty = (int) Math.max(GameConfig.HUD_HEIGHT + 52, b.getY() - 12);
            Polygon tri = new Polygon(new int[]{cx - 13, cx + 13, cx}, new int[]{ty, ty, ty - 22}, 3);
            g.setColor(new Color(0xFFD93D)); g.fillPolygon(tri);
            g.setColor(new Color(0x05051A)); g.setStroke(new BasicStroke(2f)); g.drawPolygon(tri);
            Theme.textCenter(g, "!", cx, ty - 3, Theme.font(14f), new Color(0x05051A));
        }
    }

    private void drawCoreShield(Graphics2D g, Boss b) {
        boolean flicker = b.isShieldFlickering() && ((int) (clock * 14)) % 2 == 0;
        if (flicker) return;                                                    // parpadea antes de abrirse
        int cx = (int) (b.getX() + b.getWidth() / 2.0), cy = (int) b.getCenterY();
        int rx = b.getType() == BossType.LEVIATHAN ? (int) (b.getWidth() * 0.56) : 66, ry = b.getType() == BossType.LEVIATHAN ? (int) (b.getHeight() * 0.68) : 66;
        int rgb = b.getType() == BossType.LEVIATHAN ? 0xFF3B8D : 0x4DE1FF;
        g.setColor(Theme.alpha(new Color(rgb), 34)); g.fillOval(cx - rx, cy - ry, 2 * rx, 2 * ry);
        g.setStroke(new BasicStroke(3f)); g.setColor(Theme.alpha(new Color(rgb), 200)); g.drawOval(cx - rx, cy - ry, 2 * rx, 2 * ry);
        g.setStroke(new BasicStroke(1.5f)); g.setColor(Theme.alpha(Color.WHITE, 110));
        for (int i = 0; i < 6; i++) {                                           // paneles hexagonales que giran
            double a = clock * 0.8 + i * Math.PI / 3;
            g.drawLine((int) (cx + Math.cos(a) * rx), (int) (cy + Math.sin(a) * ry), (int) (cx + Math.cos(a + Math.PI / 3) * rx), (int) (cy + Math.sin(a + Math.PI / 3) * ry));
        }
    }

    private void drawBeams(Graphics2D g, GameEngine e) {
        for (BossBeam b : e.getBeams()) {
            int x = (int) b.getX(), top = GameConfig.HUD_HEIGHT, h = GameConfig.GROUND_Y - top, w = b.getWidth();
            if (b.isWarning()) {                                                // aviso: línea fina intermitente y columna tenue
                double k = b.getWarnProgress();
                boolean on = ((int) (clock * (6 + 16 * k))) % 2 == 0;
                g.setColor(Theme.alpha(new Color(0xFF3B3B), 20 + (int) (50 * k))); g.fillRect(x, top, w, h);
                if (on) {
                    g.setColor(Theme.alpha(new Color(0xFF5A5A), 200));
                    for (int yy = top; yy < top + h; yy += 18) g.fillRect(x + w / 2 - 1, yy, 3, 9);
                }
                for (int ty : new int[]{top + 40, GameConfig.GROUND_Y - 14}) {
                    Polygon tri = new Polygon(new int[]{x + w / 2 - 11, x + w / 2 + 11, x + w / 2}, new int[]{ty, ty, ty - 19}, 3);
                    g.setColor(on ? new Color(0xFFD93D) : new Color(0xFF3B3B)); g.fillPolygon(tri);
                }
            } else if (b.isDangerous()) {                                       // láser activo
                double jitter = Math.sin(clock * 80) * 2;
                g.setColor(Theme.alpha(new Color(0xFF3B3B), 90)); g.fillRect(x - 8, top, w + 16, h);
                g.setColor(Theme.alpha(new Color(0xFF8A5A), 190)); g.fillRect(x + (int) jitter, top, w, h);
                g.setColor(Color.WHITE); g.fillRect(x + w / 2 - 5, top, 10, h);
            }
        }
    }

    // ------------------------------------------------------------------ mensajes de fase
    private static String commas(int n) { return String.format("%,d", n).replace(',', '.'); }

    private void drawOverlay(Graphics2D g, GameEngine e, int w) {
        switch (e.getPhase()) {
            case READY -> {
                double elapsed = 2.2 - e.getPhaseTimer();
                double k = Math.min(1, elapsed / 0.3);
                double scale = 1 + 0.9 * (1 - k) * (1 - k);                      // entra «creciendo»
                Theme.textCenter(g, "SECTOR " + e.getSector() + " · " + com.spaceinvaders.managers.LevelManager.sectorName(e.getSector()), w / 2, 286, Theme.font(18f), Theme.PINK);
                Graphics2D t = (Graphics2D) g.create();
                t.translate(w / 2.0, 340);
                t.scale(scale, scale);
                Theme.glowText(t, "OLEADA " + e.getWave() + " DE " + com.spaceinvaders.config.GameConfig.WAVES_PER_SECTOR, 0, 0, Theme.font(44f), Theme.CYAN);
                t.dispose();
                Theme.textCenter(g, "NIVEL " + e.getLevel() + "  ·  " + e.getDifficulty(), w / 2, 378, Theme.font(18f), Theme.TEXT);
                if (e.getObjective() != null && e.getObjective().getType() != com.spaceinvaders.game.ObjectiveType.ELIMINATE) {
                    Theme.textCenter(g, "OBJETIVO: " + e.getObjective().getType().getShortName(), w / 2, 410, Theme.font(16f), Theme.GREEN);
                    Theme.textCenter(g, e.getObjective().getType().getDescription(), w / 2, 432, Theme.font(12f), Theme.TEXT);
                }
                if (((int) (clock * 3)) % 2 == 0) Theme.textCenter(g, "¡PREPÁRATE!", w / 2, 462, Theme.font(18f), Theme.YELLOW);
                if (e.getLevel() == 1) drawControlsHint(g, e, w, 500);
                for (Player p : e.getPlayers()) {
                    if (e.getPlayerCount() == 2)
                        Theme.textCenter(g, "J" + (p.getIndex() + 1), (int) p.getCenterX(), (int) p.getY() - 12, Theme.font(14f), p.getIndex() == 0 ? Theme.P1 : Theme.P2);
                }
            }
            case LEVEL_CLEAR -> drawWaveSummary(g, e, w);
            case BOSS_WARNING -> drawBossWarning(g, e, w);
            case BOSS_INTRO -> {
                Boss b = e.getBoss();
                double rem = e.getPhaseTimer(), el = Boss.ENTER_TIME - rem;
                float a = (float) Math.max(0, Math.min(1, Math.min(el / 0.5, rem / 0.7)));
                Composite old = g.getComposite();
                g.setComposite(AlphaComposite.getInstance(AlphaComposite.SRC_OVER, a));
                Theme.glowText(g, b.getName(), w / 2, 400, Theme.font(46f), new Color(b.getType().getRgb()));
                Theme.textCenter(g, b.getType().getSubtitle(), w / 2, 432, Theme.font(14f), Theme.TEXT);
                g.setComposite(old);
            }
            case BOSS_DEFEAT -> {
                if (e.getPhaseTimer() < 2.6) Theme.glowText(g, "¡JEFE DESTRUIDO!", w / 2, 400, Theme.font(40f), Theme.YELLOW);
            }
            case UPGRADE_CHOICE -> CampaignScreens.drawUpgrade(g, e, w, clock);
            case SECTOR_CLEAR -> CampaignScreens.drawSectorClear(g, e, w, clock);
            default -> { }
        }
    }

    private void panel(Graphics2D g, int x, int y, int w, int h, Color edge) {
        g.setColor(Theme.alpha(new Color(0x05051A), 225)); g.fillRoundRect(x, y, w, h, 16, 16);
        g.setColor(Theme.alpha(edge, 200)); g.setStroke(new BasicStroke(2.5f)); g.drawRoundRect(x, y, w, h, 16, 16);
    }

    /** Resumen breve de la oleada: enemigos eliminados, puntos y poderes obtenidos. */
    private void drawWaveSummary(Graphics2D g, GameEngine e, int w) {
        WaveSummary s = e.getLastWaveSummary();
        int x = w / 2 - 250, y = 200, ww = 500, hh = 280;
        panel(g, x, y, ww, hh, Theme.GREEN);
        Theme.glowText(g, "¡OLEADA " + (s != null ? s.wave() : e.getWave()) + " COMPLETADA!", w / 2, y + 44, Theme.font(28f), Theme.GREEN);
        if (s != null) {
            Font f = Theme.font(17f);
            Theme.text(g, "ENEMIGOS ELIMINADOS", x + 36, y + 90, f, Theme.TEXT);
            Theme.textRight(g, String.valueOf(s.kills()), x + ww - 36, y + 90, f, Theme.CYAN);
            Theme.text(g, "PUNTOS (BONUS +" + s.bonus() + ")", x + 36, y + 122, f, Theme.TEXT);
            Theme.textRight(g, "+" + commas(s.points()), x + ww - 36, y + 122, f, Theme.YELLOW);
            Theme.text(g, "PODERES OBTENIDOS", x + 36, y + 154, f, Theme.TEXT);
            String pw = powerUpSummary(s);
            Theme.textRight(g, pw, x + ww - 36, y + 154, Theme.font(pw.length() > 26 ? 12f : 15f), Theme.PINK);
            Theme.text(g, "OBJETIVO: " + s.objective().getShortName(), x + 36, y + 186, f, Theme.TEXT);
            String res = s.objective() == com.spaceinvaders.game.ObjectiveType.ELIMINATE ? "CUMPLIDO"
                    : s.objectiveOk() ? "CUMPLIDO +" + s.objectiveBonus() : "FALLIDO";
            Theme.textRight(g, res, x + ww - 36, y + 186, f, s.objectiveOk() ? Theme.GREEN : Theme.RED);
        }
        boolean last = e.getWave() >= GameConfig.WAVES_PER_SECTOR;
        Theme.textCenter(g, last ? "¡BARRA DE PROGRESO COMPLETA!" : "SIGUIENTE: OLEADA " + (e.getWave() + 1) + " DE " + GameConfig.WAVES_PER_SECTOR, w / 2, y + 232, Theme.font(15f), last ? Theme.YELLOW : Theme.DIM);
        if (last) Theme.textCenter(g, "PREPÁRATE PARA EL JEFE", w / 2, y + 256, Theme.font(13f), Theme.RED);
    }

    private static String powerUpSummary(WaveSummary s) {
        if (s.powerUps().isEmpty()) return "NINGUNO";
        java.util.Map<String, Integer> n = new java.util.LinkedHashMap<>();
        for (String p : s.powerUps()) n.merge(p, 1, Integer::sum);
        StringBuilder sb = new StringBuilder();
        for (var en : n.entrySet()) { if (sb.length() > 0) sb.append(", "); sb.append(en.getKey()); if (en.getValue() > 1) sb.append(" ×").append(en.getValue()); }
        return sb.toString();
    }

    /** «¡JEFE INMINENTE!»: bandas de peligro, rótulo parpadeante y el nombre del jefe que viene. */
    private void drawBossWarning(Graphics2D g, GameEngine e, int w) {
        int y = 250, h = 150;
        boolean on = ((int) (clock * 5)) % 2 == 0;
        g.setColor(Theme.alpha(new Color(0x2A0508), 215)); g.fillRect(0, y, w, h);
        for (int band : new int[]{y, y + h - 14}) {                               // franjas de peligro que se desplazan
            for (int i = -2; i < w / 28 + 2; i++) {
                int ox = (int) ((clock * 90) % 56) + i * 56;
                Polygon p = new Polygon(new int[]{ox, ox + 28, ox + 42, ox + 14}, new int[]{band + 14, band + 14, band, band}, 4);
                g.setColor(new Color(0xFFD93D)); g.fillPolygon(p);
            }
        }
        com.spaceinvaders.entities.BossType bt = com.spaceinvaders.managers.LevelManager.bossFor(e.getSector());
        Theme.glowText(g, "¡JEFE INMINENTE!", w / 2, y + 66, Theme.font(46f), on ? Theme.RED : Color.WHITE);
        Theme.textCenter(g, "SECTOR " + e.getSector() + " · " + bt.getLabel(), w / 2, y + 100, Theme.font(20f), new Color(bt.getRgb()));
        Theme.textCenter(g, bt.getSubtitle(), w / 2, y + 126, Theme.font(13f), Theme.TEXT);
    }

    private void drawControlsHint(Graphics2D g, GameEngine e, int w, int top) {
        Font f = Theme.font(13f), f2 = Theme.font(11f);
        if (e.getPlayerCount() == 1) {
            Theme.textCenter(g, "← → MOVER   ·   ESPACIO DISPARAR   ·   ESC PAUSA", w / 2, top, f, Theme.DIM);
            Theme.textCenter(g, "PODERES: " + Controls.describe(1, 0), w / 2, top + 22, f2, Theme.DIM);
        } else {
            Theme.textCenter(g, "J1: A D MOVER · F DISPARAR · " + Controls.describe(2, 0), w / 2, top, f2, Theme.P1);
            Theme.textCenter(g, "J2: ← → MOVER · ESPACIO DISPARAR · " + Controls.describe(2, 1), w / 2, top + 22, f2, Theme.P2);
            Theme.textCenter(g, "ESC PAUSA", w / 2, top + 44, f, Theme.DIM);
        }
    }
}

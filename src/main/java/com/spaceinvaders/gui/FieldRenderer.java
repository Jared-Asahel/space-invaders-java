package com.spaceinvaders.gui;

import com.spaceinvaders.config.GameConfig;
import com.spaceinvaders.entities.*;
import com.spaceinvaders.game.GameEngine;
import com.spaceinvaders.game.ObjectiveType;
import com.spaceinvaders.game.WaveObjective;

import java.awt.*;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
import java.util.Random;

/**
 * Elementos del campo que no son naves ni disparos: decorado ambiental del sector (planetas, asteroides, nebulosas: siempre
 * MUY tenues y por debajo de los proyectiles), objetivos alternativos (satélite, generadores), meteoros señalizados y las zonas
 * especiales de los jefes (torretas, hangar, núcleo, pilares). Solo dibuja; no modifica el motor.
 */
final class FieldRenderer {
    private static final int ROCKS = 7;
    private final double[] rockX = new double[ROCKS], rockY = new double[ROCKS], rockV = new double[ROCKS], rockR = new double[ROCKS], rockSpin = new double[ROCKS];
    private final double[][] rockShape = new double[ROCKS][8];

    FieldRenderer() {
        Random r = new Random(77);
        for (int i = 0; i < ROCKS; i++) {
            rockX[i] = r.nextDouble() * GameConfig.WIDTH; rockY[i] = 330 + r.nextDouble() * 170;
            rockV[i] = (6 + r.nextDouble() * 14) * (r.nextBoolean() ? 1 : -1); rockR[i] = 8 + r.nextDouble() * 16; rockSpin[i] = r.nextDouble() * 6;
            for (int k = 0; k < 8; k++) rockShape[i][k] = 0.7 + r.nextDouble() * 0.45;
        }
    }

    void tick(double dt) {
        for (int i = 0; i < ROCKS; i++) {
            rockX[i] += rockV[i] * dt; rockSpin[i] += dt * 0.15 * Math.signum(rockV[i]);
            if (rockX[i] > GameConfig.WIDTH + 40) rockX[i] = -40; else if (rockX[i] < -40) rockX[i] = GameConfig.WIDTH + 40;
        }
    }

    // ------------------------------------------------------------------ decorado ambiental (detrás de todo)
    /** Planetas, nebulosas y asteroides tenues en el espacio vacío del campo; el tema cambia con el sector. */
    void drawAmbient(Graphics2D g, GameEngine e, double clock) {
        int theme = ((e.getSector() - 1) % 4);
        Composite old = g.getComposite();
        switch (theme) {
            case 0 -> {                                                           // planeta con anillos
                planet(g, 96, 420, 62, 0x2A5BA8, 0.30f, true);
                rocks(g, 0x6E7A99, 0.22f, 4);
            }
            case 1 -> rocks(g, 0x8A7A6A, 0.26f, ROCKS);                           // cinturón de asteroides
            case 2 -> {                                                           // nebulosa
                nebula(g, 140, 400, 150, 0x2BD9FF, 0.10f, clock);
                nebula(g, 650, 360, 170, 0xFF4FD8, 0.09f, clock + 2);
                rocks(g, 0x7A6E8A, 0.18f, 3);
            }
            default -> {                                                          // gigante roja y escombros
                planet(g, 690, 430, 70, 0xB03020, 0.30f, false);
                nebula(g, 690, 430, 130, 0xFF3B3B, 0.07f, clock);
                rocks(g, 0x7A5A5A, 0.22f, 5);
            }
        }
        // franjas de polvo en los márgenes laterales (siempre vacíos)
        g.setPaint(new GradientPaint(0, 0, new Color(255, 255, 255, 14), 60, 0, new Color(255, 255, 255, 0)));
        g.fillRect(0, GameConfig.HUD_HEIGHT, 60, GameConfig.GROUND_Y - GameConfig.HUD_HEIGHT);
        g.setPaint(new GradientPaint(GameConfig.WIDTH - 60, 0, new Color(255, 255, 255, 0), GameConfig.WIDTH, 0, new Color(255, 255, 255, 14)));
        g.fillRect(GameConfig.WIDTH - 60, GameConfig.HUD_HEIGHT, 60, GameConfig.GROUND_Y - GameConfig.HUD_HEIGHT);
        g.setComposite(old);
    }

    private void planet(Graphics2D g, int cx, int cy, int r, int rgb, float alpha, boolean rings) {
        Color c = new Color(rgb);
        g.setPaint(new RadialGradientPaint(cx - r * 0.3f, cy - r * 0.3f, r * 1.3f, new float[]{0f, 1f},
                new Color[]{Theme.alpha(Theme.mix(c, Color.WHITE, 0.35), (int) (alpha * 255)), Theme.alpha(Theme.mix(c, Color.BLACK, 0.7), (int) (alpha * 255))}));
        g.fill(new Ellipse2D.Double(cx - r, cy - r, 2 * r, 2 * r));
        if (rings) {
            g.setStroke(new BasicStroke(4f));
            g.setColor(Theme.alpha(new Color(0xB8C4E8), (int) (alpha * 200)));
            g.draw(new Ellipse2D.Double(cx - r * 1.7, cy - r * 0.35, r * 3.4, r * 0.7));
        }
    }

    private void nebula(Graphics2D g, int cx, int cy, int r, int rgb, float alpha, double t) {
        double breathe = 1 + 0.06 * Math.sin(t * 0.4);
        int rr = (int) (r * breathe);
        g.setPaint(new RadialGradientPaint(cx, cy, rr, new float[]{0f, 1f}, new Color[]{Theme.alpha(new Color(rgb), (int) (alpha * 255)), Theme.alpha(new Color(rgb), 0)}));
        g.fill(new Ellipse2D.Double(cx - rr, cy - rr, 2 * rr, 2 * rr));
    }

    private void rocks(Graphics2D g, int rgb, float alpha, int n) {
        for (int i = 0; i < Math.min(n, ROCKS); i++) {
            Polygon p = new Polygon();
            for (int k = 0; k < 8; k++) {
                double a = k * Math.PI / 4 + rockSpin[i], rr = rockR[i] * rockShape[i][k];
                p.addPoint((int) (rockX[i] + Math.cos(a) * rr), (int) (rockY[i] + Math.sin(a) * rr));
            }
            g.setColor(Theme.alpha(new Color(rgb), (int) (alpha * 255))); g.fillPolygon(p);
            g.setColor(Theme.alpha(Color.WHITE, (int) (alpha * 60))); g.setStroke(new BasicStroke(1f)); g.drawPolygon(p);
        }
    }

    // ------------------------------------------------------------------ objetivos y peligros
    void drawObjectives(Graphics2D g, GameEngine e, double clock) {
        WaveObjective o = e.getObjective();
        if (o != null && e.getBoss() == null) {
            if (o.getSatellite() != null && !o.getSatellite().isDestroyed()) satellite(g, o.getSatellite(), clock);
            if (!o.getGenerators().isEmpty()) generators(g, o, clock);
        }
        for (Hazard h : e.getHazards()) hazard(g, h, clock);
    }

    private void satellite(Graphics2D g, Satellite s, double clock) {
        int x = (int) s.getX(), y = (int) s.getY();
        boolean flash = s.getFlash() > 0;
        Color panel = flash ? Color.WHITE : new Color(0x4D8DFF), body = flash ? Color.WHITE : new Color(0xC8D4F0);
        g.setColor(Theme.alpha(new Color(0x37E8FF), 40)); g.fillOval(x - 8, y - 8, Satellite.WIDTH + 16, Satellite.HEIGHT + 16);     // aura
        g.setColor(panel); g.fillRect(x, y + 8, 12, 16); g.fillRect(x + 34, y + 8, 12, 16);
        g.setColor(Theme.alpha(Color.BLACK, 90));
        for (int i = 0; i < 3; i++) { g.drawLine(x + 4 * (i + 1), y + 8, x + 4 * (i + 1), y + 24); g.drawLine(x + 34 + 4 * (i + 1), y + 8, x + 34 + 4 * (i + 1), y + 24); }
        g.setColor(body); g.fillRoundRect(x + 14, y + 8, 18, 16, 5, 5);
        g.setColor(new Color(0x37E8FF)); g.fillOval(x + 19, y + 12, 8, 8);
        g.setColor(body); g.drawArc(x + 15, y - 2, 16, 14, 0, 180);
        g.drawLine(x + 23, y + 5, x + 23, y + 8);
        if (((int) (clock * 2)) % 2 == 0) { g.setColor(Theme.RED); g.fillOval(x + 21, y - 6, 4, 4); }
        for (int i = 0; i < Satellite.MAX_HP; i++) {                                    // integridad: 6 casillas
            g.setColor(i < s.getHp() ? Theme.mix(Theme.RED, Theme.GREEN, s.getHp() / (double) Satellite.MAX_HP) : new Color(0x2A2D55));
            g.fillRect(x + 1 + i * 8, y + Satellite.HEIGHT + 4, 6, 4);
        }
        Theme.textCenter(g, "SATÉLITE", x + Satellite.WIDTH / 2, y - 12, Theme.font(9f), Theme.alpha(Theme.CYAN, 200));
    }

    private void generators(Graphics2D g, WaveObjective o, double clock) {
        Random r = new Random((long) (clock * 24));
        var gens = o.getGenerators();
        for (int i = 0; i + 1 < gens.size(); i++) {                                     // arcos eléctricos entre generadores vivos
            Generator a = gens.get(i), b = gens.get(i + 1);
            if (a.isDestroyed() || b.isDestroyed()) continue;
            g.setColor(Theme.alpha(new Color(0xFFB02E), 120)); g.setStroke(new BasicStroke(1.5f));
            int px = (int) a.getCenterX(), py = (int) a.getY() + 14;
            for (int k = 1; k <= 6; k++) {
                int nx = (int) (a.getCenterX() + (b.getCenterX() - a.getCenterX()) * k / 6.0), ny = (int) (b.getY() + 14 + (k < 6 ? r.nextInt(11) - 5 : 0));
                g.drawLine(px, py, nx, ny); px = nx; py = ny;
            }
        }
        for (Generator gen : gens) {
            int x = (int) gen.getX(), y = (int) gen.getY();
            if (gen.isDestroyed()) {                                                     // ruinas humeantes
                g.setColor(new Color(0x2A2438)); g.fillRect(x + 4, y + 30, 36, 16);
                g.setColor(Theme.alpha(new Color(0x808090), 90)); g.fillOval(x + 10 + (int) (Math.sin(clock * 3) * 4), y + 10, 14, 14);
                continue;
            }
            boolean flash = gen.getFlash() > 0;
            g.setColor(flash ? Color.WHITE : new Color(0x5A3A8A)); g.fillRect(x + 4, y + 22, 36, 22);
            g.setColor(flash ? Color.WHITE : new Color(0x8A5AD0)); g.fillRect(x + 10, y + 8, 24, 16);
            double pulse = 0.5 + 0.5 * Math.sin(clock * 5 + x);
            g.setColor(Theme.alpha(new Color(0xFFB02E), (int) (80 + 90 * pulse))); g.fillOval(x + 8, y + 2, 28, 28);
            g.setColor(new Color(0xFFE08A)); g.fillOval(x + 15, y + 9, 14, 14);
            g.setColor(new Color(0x15163F)); g.fillRect(x, y + HEIGHT_OFF, Generator.WIDTH, 5);
            g.setColor(Theme.mix(Theme.RED, Theme.GREEN, gen.getHp() / (double) gen.getMaxHp()));
            g.fillRect(x, y + HEIGHT_OFF, (int) Math.round(Generator.WIDTH * gen.getHp() / (double) gen.getMaxHp()), 5);
        }
    }
    private static final int HEIGHT_OFF = Generator.HEIGHT + 3;

    private void hazard(Graphics2D g, Hazard h, double clock) {
        int x = (int) h.getX(), w = Hazard.SIZE, cx = x + w / 2;
        if (h.isWarning()) {                                                            // columna de aviso: no tapa nada (muy tenue) y parpadea cada vez más rápido
            double k = h.getWarnProgress();
            boolean on = ((int) (clock * (5 + 14 * k))) % 2 == 0;
            g.setColor(Theme.alpha(new Color(0xFFB02E), (int) (14 + 30 * k))); g.fillRect(x - 4, GameConfig.HUD_HEIGHT, w + 8, GameConfig.GROUND_Y - GameConfig.HUD_HEIGHT);
            if (on) { g.setColor(Theme.alpha(new Color(0xFFB02E), 190)); for (int yy = GameConfig.HUD_HEIGHT; yy < GameConfig.GROUND_Y; yy += 22) g.fillRect(cx - 1, yy, 2, 8); }
            for (int ty : new int[]{GameConfig.HUD_HEIGHT + 34, GameConfig.GROUND_Y - 12}) {
                Polygon tri = new Polygon(new int[]{cx - 10, cx + 10, cx}, new int[]{ty, ty, ty - 17}, 3);
                g.setColor(on ? new Color(0xFFD93D) : new Color(0xFF8A2B)); g.fillPolygon(tri);
            }
            Theme.textCenter(g, "METEORO", cx, GameConfig.HUD_HEIGHT + 56, Theme.font(9f), Theme.alpha(new Color(0xFFD93D), 220));
            return;
        }
        Polygon p = new Polygon();
        for (int k = 0; k < 8; k++) {
            double a = k * Math.PI / 4 + h.getSpin(), r = (w / 2.0) * (0.75 + 0.25 * ((k * 5 + 3) % 4) / 3.0);
            p.addPoint((int) (h.getCenterX() + Math.cos(a) * r), (int) (h.getCenterY() + Math.sin(a) * r));
        }
        g.setColor(Theme.alpha(new Color(0xFF8A2B), 90)); g.fillOval(x - 6, (int) h.getY() - 18, w + 12, w + 26);      // estela de fuego
        g.setColor(new Color(0xA39A8C)); g.fillPolygon(p);
        g.setColor(new Color(0x5E5850)); g.setStroke(new BasicStroke(2f)); g.drawPolygon(p);
    }

    // ------------------------------------------------------------------ zonas especiales de los jefes
    void drawBossParts(Graphics2D g, GameEngine e, double clock) {
        Boss b = e.getBoss();
        if (b == null || b.getState() != Boss.State.ACTIVE) return;
        boolean blink = ((int) (clock * 6)) % 2 == 0;
        for (BossPart p : b.getParts()) {
            Rectangle2D r = p.bounds(b);
            int x = (int) r.getX(), y = (int) r.getY(), w = (int) r.getWidth(), h = (int) r.getHeight();
            switch (p.getKind()) {
                case TURRET_L, TURRET_R, PYLON_L, PYLON_R -> {
                    if (!p.isAlive()) {                                                   // destruido: humo y chispas
                        g.setColor(Theme.alpha(new Color(0x15151F), 190)); g.fillRect(x, y, w, h);
                        if (blink) { g.setColor(Theme.alpha(new Color(0xFFB02E), 200)); g.fillOval(x + w / 2 - 3 + (int) (Math.sin(clock * 9) * 6), y + h / 2 - 3, 6, 6); }
                        break;
                    }
                    boolean pylon = p.getKind() == BossPart.Kind.PYLON_L || p.getKind() == BossPart.Kind.PYLON_R;
                    Color c = pylon ? new Color(0xFF3B8D) : new Color(0xFF5A3C);
                    g.setColor(Theme.alpha(c, 50 + (int) (60 * (0.5 + 0.5 * Math.sin(clock * 5))))); g.fillRect(x, y, w, h);
                    g.setColor(Theme.alpha(c, 230)); g.setStroke(new BasicStroke(2f)); g.drawRect(x, y, w, h);
                    int bw = Math.min(w, 40), bx = x + (w - bw) / 2, by = y - 8;
                    g.setColor(new Color(0x15163F)); g.fillRect(bx, by, bw, 5);
                    g.setColor(Theme.mix(Theme.RED, Theme.GREEN, p.getHp() / (double) p.getMaxHp())); g.fillRect(bx, by, (int) Math.round(bw * p.getHp() / (double) p.getMaxHp()), 5);
                }
                case HANGAR -> {
                    if (b.isHangarOpen()) {
                        g.setColor(Theme.alpha(new Color(0xFFE14D), 90 + (blink ? 70 : 0))); g.fillRect(x, y, w, h);
                        g.setColor(new Color(0xFFE14D)); g.setStroke(new BasicStroke(2f)); g.drawRect(x, y, w, h);
                        Theme.textCenter(g, "¡PUNTO DÉBIL!", x + w / 2, y + h + 14, Theme.font(11f), blink ? Theme.YELLOW : Color.WHITE);
                    }
                }
                case CORE -> {
                    if (!b.isShielded()) {
                        g.setColor(Theme.alpha(new Color(0x39FF88), 120 + (blink ? 60 : 0))); g.setStroke(new BasicStroke(2f));
                        g.drawOval(x - 2, y - 2, w + 4, h + 4);
                        if (b.getType() == BossType.CORE || b.getType() == BossType.LEVIATHAN) Theme.textCenter(g, "NÚCLEO ×2", x + w / 2, y + h + 14, Theme.font(10f), Theme.GREEN);
                    }
                }
            }
        }
        if (b.getType() == BossType.LEVIATHAN) leviathanHints(g, b, clock, blink);
    }

    /** Enlaces del escudo y cuenta atrás de los pilares del Leviatán: hay que romper los DOS a tiempo. */
    private void leviathanHints(Graphics2D g, Boss b, double clock, boolean blink) {
        BossPart pl = b.getPart(BossPart.Kind.PYLON_L), pr = b.getPart(BossPart.Kind.PYLON_R), core = b.getPart(BossPart.Kind.CORE);
        Rectangle2D c = core.bounds(b);
        if (b.isShielded()) {
            for (BossPart p : new BossPart[]{pl, pr}) {
                if (!p.isAlive()) continue;
                Rectangle2D r = p.bounds(b);
                g.setColor(Theme.alpha(new Color(0xFF3B8D), 130)); g.setStroke(new BasicStroke(2f));
                g.drawLine((int) r.getCenterX(), (int) r.getCenterY(), (int) c.getCenterX(), (int) c.getCenterY());
            }
        }
        double win = b.getPylonWindow();
        if (win > 0) {
            BossPart dead = pl.isAlive() ? pr : pl, alive = pl.isAlive() ? pl : pr;
            Rectangle2D rd = dead.bounds(b), ra = alive.bounds(b);
            Theme.textCenter(g, String.format("¡DESTRUYE EL OTRO PILAR! %.1f s", win), (int) ra.getCenterX(), (int) ra.getY() - 18, Theme.font(12f), blink ? Theme.YELLOW : Theme.RED);
            g.setColor(Theme.alpha(Theme.YELLOW, 200)); g.setStroke(new BasicStroke(3f)); g.drawRect((int) ra.getX() - 3, (int) ra.getY() - 3, (int) ra.getWidth() + 6, (int) ra.getHeight() + 6);
        }
        if (b.getExposedTime() > 0)
            Theme.textCenter(g, String.format("ESCUDO CAÍDO · NÚCLEO EXPUESTO %.1f s", b.getExposedTime()), (int) (b.getX() + b.getWidth() / 2), (int) b.getY() + b.getHeight() + 22, Theme.font(12f), Theme.GREEN);
    }

    // ------------------------------------------------------------------ banner de objetivo (bajo la cabecera)
    void drawObjectiveBanner(Graphics2D g, GameEngine e, int w, double clock) {
        GameEngine.Phase ph = e.getPhase();
        if (ph != GameEngine.Phase.PLAYING || e.getBoss() != null || e.getObjective() == null) return;
        WaveObjective o = e.getObjective();
        ObjectiveType t = o.getType();
        int y = GameConfig.HUD_HEIGHT + 14;
        String text;
        double frac = -1;
        Color c = Theme.CYAN;
        switch (t) {
            case ELIMINATE -> { text = "OBJETIVO: ELIMINA A TODOS (" + e.getAliens().size() + ")"; c = Theme.DIM; }
            case SURVIVE -> { text = String.format("OBJETIVO: SOBREVIVE · REFUERZO EN %.0f s", Math.ceil(o.getTimeLeft())); frac = 1 - o.getTimeLeft() / Math.max(1, o.getTimeTotal()); c = Theme.GREEN; }
            case SATELLITE -> { text = "OBJETIVO: PROTEGE EL SATÉLITE · INTEGRIDAD " + (o.isSatelliteLost() ? 0 : o.getSatellite().getHp()) + "/" + Satellite.MAX_HP + " Y DESPEJA LA OLEADA"; c = o.isSatelliteLost() ? Theme.RED : Theme.CYAN; }
            default -> { text = "OBJETIVO: DESTRUYE LOS GENERADORES " + (o.generatorsTotal() - o.generatorsLeft()) + "/" + o.generatorsTotal(); c = Theme.YELLOW; }
        }
        if (t == ObjectiveType.ELIMINATE) { Theme.textCenter(g, text, w / 2, y + 4, Theme.font(10f), c); return; }
        int bw = 420, bx = (w - bw) / 2;
        g.setColor(Theme.alpha(new Color(0x05051A), 170)); g.fillRoundRect(bx - 8, y - 12, bw + 16, frac >= 0 ? 28 : 20, 8, 8);
        Theme.textCenter(g, text, w / 2, y + 2, Theme.font(11f), c);
        if (frac >= 0) { g.setColor(new Color(0x15163F)); g.fillRect(bx, y + 6, bw, 4); g.setColor(c); g.fillRect(bx, y + 6, (int) (bw * Math.max(0, Math.min(1, frac))), 4); }
    }
}

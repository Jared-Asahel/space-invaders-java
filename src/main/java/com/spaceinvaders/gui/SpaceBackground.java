package com.spaceinvaders.gui;

import java.awt.*;
import java.awt.image.BufferedImage;
import java.util.Random;

/**
 * Fondo espacial animado: degradado azul marino, nebulosas sutiles que se desplazan lentamente (imagen
 * pre-renderizada una sola vez, barata de dibujar), estrellas con parpadeo en tres capas de profundidad y
 * una estrella fugaz ocasional. Sólo avanza con {@link #update(double)}; {@link #paint} no cambia el estado.
 */
public class SpaceBackground {
    private static final int W = 800, H = 720, TILE = 1440;
    private static BufferedImage nebula;       // compartida por todas las instancias
    private BufferedImage base;                // degradado + velo de color, en caché mientras no cambie el tamaño ni el color
    private int baseKey;

    private final double[] x, y, speed, phase;
    private final int[] size;
    private final double[] twinkle;
    private double time, nebulaOffset;
    private double shootT = -1, shootX, shootY, nextShoot = 4;
    private final Random rng;

    public SpaceBackground(long seed, int starCount) {
        rng = new Random(seed);
        x = new double[starCount]; y = new double[starCount]; speed = new double[starCount];
        phase = new double[starCount]; twinkle = new double[starCount]; size = new int[starCount];
        for (int i = 0; i < starCount; i++) {
            x[i] = rng.nextInt(W); y[i] = rng.nextInt(H);
            int layer = rng.nextInt(10) < 6 ? 0 : rng.nextInt(10) < 7 ? 1 : 2;     // más estrellas lejanas
            size[i] = layer == 0 ? 1 : layer == 1 ? 2 : 3;
            speed[i] = 6 + layer * 14 + rng.nextDouble() * 6;
            phase[i] = rng.nextDouble() * 6.28; twinkle[i] = 1.2 + rng.nextDouble() * 2.5;
        }
    }

    private static synchronized BufferedImage nebula() {
        if (nebula != null) return nebula;
        BufferedImage img = new BufferedImage(W, TILE, BufferedImage.TYPE_INT_ARGB_PRE);
        Graphics2D g = img.createGraphics();
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        Random r = new Random(2026);
        int[] colors = {0x6A2CFF, 0xFF3DB8, 0x1E6BFF, 0x14C8D0, 0x8F3CFF};
        for (int i = 0; i < 12; i++) {
            float cx = r.nextInt(W), cy = r.nextInt(TILE), rad = 170 + r.nextInt(190);
            int rgb = colors[r.nextInt(colors.length)];
            Color inner = new Color((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, 34 + r.nextInt(30));
            Color outer = new Color((rgb >> 16) & 255, (rgb >> 8) & 255, rgb & 255, 0);
            for (int dy = -TILE; dy <= TILE; dy += TILE) {          // se repite arriba y abajo para que el bucle sea continuo
                g.setPaint(new RadialGradientPaint(cx, cy + dy, rad, new float[]{0f, 1f}, new Color[]{inner, outer}));
                g.fillRect(0, 0, W, TILE);
            }
        }
        g.dispose();
        nebula = img;
        return img;
    }

    public void update(double dt) {
        time += dt;
        nebulaOffset = (nebulaOffset + dt * 5) % TILE;
        for (int i = 0; i < y.length; i++) { y[i] += speed[i] * dt; if (y[i] > H) { y[i] -= H; x[i] = rng.nextInt(W); } }
        nextShoot -= dt;
        if (shootT < 0 && nextShoot <= 0) { shootT = 0; shootX = 120 + rng.nextInt(500); shootY = 30 + rng.nextInt(200); nextShoot = 7 + rng.nextDouble() * 8; }
        if (shootT >= 0) { shootT += dt; if (shootT > 0.7) shootT = -1; }
    }

    /** Pinta el fondo. {@code tint} colorea ligeramente el degradado (cada nivel tiene el suyo). */
    public void paint(Graphics2D g, int w, int h, Color tint) {
        int key = tint.getRGB() * 31 + w * 7 + h;
        if (base == null || key != baseKey) {                      // se recalcula sólo al cambiar de nivel o de tamaño
            base = new BufferedImage(w, h, BufferedImage.TYPE_INT_RGB);
            Graphics2D b = base.createGraphics();
            b.setPaint(new GradientPaint(0, 0, new Color(0x03031A), 0, h, Theme.mix(new Color(0x0A0A2E), tint, 0.45)));
            b.fillRect(0, 0, w, h);
            b.dispose();
            baseKey = key;
        }
        g.drawImage(base, 0, 0, null);
        BufferedImage n = nebula();
        int off = (int) nebulaOffset;
        if (w == W && h == H) {                                   // tamaño nativo: sin escalado (mucho más barato)
            g.drawImage(n, 0, off - TILE, null);
            g.drawImage(n, 0, off, null);
        } else {
            g.drawImage(n, 0, off - TILE, w, TILE * h / H, null);
            g.drawImage(n, 0, off, w, TILE * h / H, null);
        }
        for (int i = 0; i < x.length; i++) {
            double tw = 0.55 + 0.45 * Math.sin(time * twinkle[i] + phase[i]);
            int a = (int) ((60 + size[i] * 50) * tw);
            g.setColor(new Color(255, 255, 255, Math.max(0, Math.min(255, a))));
            int sx = (int) (x[i] * w / W), sy = (int) (y[i] * h / H);
            g.fillRect(sx, sy, size[i], size[i]);
            if (size[i] == 3 && tw > 0.9) {                                // destello en cruz de las estrellas grandes
                g.setColor(new Color(255, 255, 255, 90));
                g.fillRect(sx - 3, sy + 1, 9, 1); g.fillRect(sx + 1, sy - 3, 1, 9);
            }
        }
        if (shootT >= 0) {
            double p = shootT / 0.7;
            for (int i = 0; i < 14; i++) {
                double px = shootX + (p * 260 - i * 7), py = shootY + (p * 130 - i * 3.5);
                g.setColor(new Color(200, 230, 255, (int) (200 * (1 - i / 14.0) * (1 - Math.abs(p - 0.5) * 1.2))));
                g.fillRect((int) px, (int) py, 3, 3);
            }
        }
    }
}

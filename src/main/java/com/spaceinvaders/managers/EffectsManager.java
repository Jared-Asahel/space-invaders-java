package com.spaceinvaders.managers;

import java.util.ArrayList;
import java.util.List;
import java.util.Random;

/**
 * Efectos visuales (sin lógica de juego): partículas, anillos de onda, textos flotantes,
 * temblor de pantalla y destello de color. El renderizador sólo los lee y los dibuja.
 */
public class EffectsManager {
    public static final class Particle { public double x, y, vx, vy, life, maxLife; public int rgb; public float size; }
    public static final class Ring { public double x, y, maxRadius, age, duration; public int rgb; public float width; }
    public static final class FloatingText { public double x, y, life, maxLife; public String text; public int rgb; public float size = 16f; }

    private final List<Particle> particles = new ArrayList<>();
    private final List<Ring> rings = new ArrayList<>();
    private final List<FloatingText> texts = new ArrayList<>();
    private final Random rng;
    private double shakeTime, shakeStrength, flashTime;
    private int flashRgb = 0xFF3B5C;

    public EffectsManager(Random rng) { this.rng = rng; }

    public List<Particle> getParticles() { return particles; }
    public List<Ring> getRings() { return rings; }
    public List<FloatingText> getTexts() { return texts; }
    public double getFlashAlpha() { return Math.max(0, Math.min(0.45, flashTime)); }
    public int getFlashRgb() { return flashRgb; }

    /** Explosión de partículas cuadradas con un anillo de onda. */
    public void explosion(double x, double y, int rgb, int count) {
        for (int i = 0; i < count; i++) {
            Particle p = new Particle();
            double a = rng.nextDouble() * Math.PI * 2, s = 40 + rng.nextDouble() * 210;
            p.x = x; p.y = y; p.vx = Math.cos(a) * s; p.vy = Math.sin(a) * s;
            p.maxLife = p.life = 0.35 + rng.nextDouble() * 0.6;
            p.rgb = rng.nextInt(4) == 0 ? 0xFFFFFF : rgb;
            p.size = 2 + rng.nextInt(3);
            particles.add(p);
        }
        if (count >= 12) ring(x, y, rgb, 18 + count * 0.9, 0.35, 3f);
    }

    public void ring(double x, double y, int rgb, double maxRadius, double duration, float width) {
        Ring r = new Ring();
        r.x = x; r.y = y; r.rgb = rgb; r.maxRadius = maxRadius; r.duration = duration; r.width = width;
        rings.add(r);
    }

    /** Chispa suelta (estela de motores, brillos al recoger bonus). */
    public void spark(double x, double y, double vx, double vy, double life, int rgb, float size) {
        Particle p = new Particle();
        p.x = x; p.y = y; p.vx = vx; p.vy = vy; p.maxLife = p.life = life; p.rgb = rgb; p.size = size;
        particles.add(p);
    }

    public void floatingText(String text, double x, double y, int rgb) { floatingText(text, x, y, rgb, 16f); }

    public void floatingText(String text, double x, double y, int rgb, float size) {
        FloatingText t = new FloatingText();
        t.text = text; t.x = x; t.y = y; t.rgb = rgb; t.size = size; t.maxLife = t.life = 1.1;
        texts.add(t);
    }

    public void shake(double seconds, double strength) { shakeTime = Math.max(shakeTime, seconds); shakeStrength = strength; }
    public void flash(double seconds) { flash(seconds, 0xFF3B5C); }
    public void flash(double seconds, int rgb) { flashTime = Math.max(flashTime, seconds); flashRgb = rgb; }
    public double getShakeX() { return shakeTime > 0 ? (rng.nextDouble() * 2 - 1) * shakeStrength : 0; }
    public double getShakeY() { return shakeTime > 0 ? (rng.nextDouble() * 2 - 1) * shakeStrength : 0; }

    public void update(double dt) {
        for (Particle p : particles) { p.x += p.vx * dt; p.y += p.vy * dt; p.vx *= 0.985; p.vy *= 0.985; p.life -= dt; }
        particles.removeIf(p -> p.life <= 0);
        for (Ring r : rings) r.age += dt;
        rings.removeIf(r -> r.age >= r.duration);
        for (FloatingText t : texts) { t.y -= 28 * dt; t.life -= dt; }
        texts.removeIf(t -> t.life <= 0);
        if (shakeTime > 0) shakeTime -= dt;
        if (flashTime > 0) flashTime -= dt;
    }

    public void clear() { particles.clear(); rings.clear(); texts.clear(); shakeTime = 0; flashTime = 0; }
}

package com.spaceinvaders.entities;

import com.spaceinvaders.config.GameConfig;

/**
 * Meteoro: peligro ambiental SEÑALIZADO. Primero se muestra una columna de aviso (con marcas arriba y abajo) durante
 * {@value #WARN} s y solo después cae. Un disparo lo destruye; si toca una nave, la daña. No tapa los proyectiles
 * (se dibuja por debajo de ellos y es pequeño).
 */
public class Hazard extends Entity {
    public static final double WARN = 1.6, SPEED = 250;
    public static final int SIZE = 26;
    private double warnLeft = WARN, spin, age;

    public Hazard(double x) { super(x, GameConfig.HUD_HEIGHT - SIZE, SIZE, SIZE); }

    public boolean isWarning() { return active && warnLeft > 0; }
    public double getWarnProgress() { return 1 - Math.max(0, warnLeft) / WARN; }
    public double getSpin() { return spin; }
    public double getAge() { return age; }

    @Override public void update(double dt) {
        age += dt;
        if (warnLeft > 0) { warnLeft -= dt; return; }
        y += SPEED * dt;
        spin += dt * 3.1;
        if (y > GameConfig.GROUND_Y) active = false;
    }
}

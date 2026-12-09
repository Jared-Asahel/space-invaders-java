package com.spaceinvaders.entities;

import com.spaceinvaders.config.GameConfig;

/** Dron pequeño que lanza el Portador: baja ondulando hacia la zona del jugador. Un impacto lo destruye; si toca a una nave, la daña. */
public class Drone extends Entity {
    public static final int POINTS = 25;
    private double delay, t, steerX, baseX;
    private final double amp, freq, phase, vy;

    public Drone(double x, double y, double steerX, double delay, double vy, double amp) {
        super(x, y, 24, 22);
        this.baseX = x; this.steerX = steerX; this.delay = delay; this.vy = vy; this.amp = amp;
        this.freq = 3.2; this.phase = 0;
    }

    public boolean isLaunching() { return delay > 0; }
    public double getAge() { return t; }

    @Override public void update(double dt) {
        if (delay > 0) { delay -= dt; return; }
        t += dt;
        // durante el primer segundo se desplaza suavemente hacia la columna elegida; después baja ondulando
        if (t < 1.2) baseX += Math.signum(steerX - baseX) * Math.min(Math.abs(steerX - baseX), 70 * dt);
        y += vy * dt;
        x = baseX + amp * Math.sin(t * freq + phase);
        if (y > GameConfig.GROUND_Y || x < -width || x > GameConfig.WIDTH) active = false;
    }
}

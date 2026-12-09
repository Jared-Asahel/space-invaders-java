package com.spaceinvaders.entities;

import com.spaceinvaders.config.GameConfig;

/**
 * Cañón láser del jefe: una columna vertical. Primero muestra una advertencia (línea fina que parpadea, con aviso
 * sonoro) en la posición donde caerá; luego se activa unos instantes. Hace daño una sola vez por jugador, y no
 * daña a quien esté esquivando.
 */
public class BossBeam extends Entity {
    public static final int WIDTH = 34;
    private final double warnTotal, activeTotal;
    private double warnLeft, activeLeft;
    private int hitMask;

    public BossBeam(double x, double warn, double activeTime) {
        super(x, GameConfig.HUD_HEIGHT, WIDTH, GameConfig.GROUND_Y - GameConfig.HUD_HEIGHT);
        this.warnTotal = this.warnLeft = warn;
        this.activeTotal = this.activeLeft = activeTime;
    }

    public boolean isWarning() { return active && warnLeft > 0; }
    public boolean isDangerous() { return active && warnLeft <= 0 && activeLeft > 0; }
    public double getWarnProgress() { return warnTotal <= 0 ? 1 : 1 - Math.max(0, warnLeft) / warnTotal; }
    public double getActiveProgress() { return activeTotal <= 0 ? 1 : 1 - Math.max(0, activeLeft) / activeTotal; }

    /** @return true en el instante exacto en que el láser pasa de advertencia a activo */
    public boolean advance(double dt) {
        if (!active) return false;
        if (warnLeft > 0) {
            warnLeft -= dt;
            return warnLeft <= 0;
        }
        activeLeft -= dt;
        if (activeLeft <= 0) active = false;
        return false;
    }

    @Override public void update(double dt) { advance(dt); }

    /** Marca que el jugador ya recibió este láser; devuelve false si ya lo había recibido. */
    public boolean registerHit(int playerIndex) {
        int bit = 1 << playerIndex;
        if ((hitMask & bit) != 0) return false;
        hitMask |= bit;
        return true;
    }
}

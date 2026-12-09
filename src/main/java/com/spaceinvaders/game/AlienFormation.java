package com.spaceinvaders.game;

import com.spaceinvaders.config.Difficulty;
import com.spaceinvaders.config.GameConfig;
import com.spaceinvaders.entities.Alien;

import java.util.*;

/**
 * Formación de alienígenas en filas y columnas. Se mueve en bloque: al tocar un extremo
 * desciende y cambia de dirección; su velocidad aumenta a medida que quedan menos enemigos.
 */
public class AlienFormation {
    public static final double DROP = 22;
    private static final int SPACING_X = 50, SPACING_Y = 38;

    private final List<Alien> aliens = new ArrayList<>();
    private final LevelConfig cfg;
    private final double speedMultiplier;
    private final int total;
    private double speedScale = 1.0;
    private int dir = 1;
    private double animTimer;

    public AlienFormation(LevelConfig cfg, Difficulty difficulty, int level) {
        this.cfg = cfg;
        this.speedMultiplier = difficulty.getSpeedMultiplier();
        double totalW = (cfg.cols() - 1) * SPACING_X + 36;
        double startX = (GameConfig.WIDTH - totalW) / 2.0;
        double startY = GameConfig.HUD_HEIGHT + 50 + 14 * Math.min(level - 1, 5);
        for (int r = 0; r < cfg.rows(); r++) {
            var type = cfg.rowTypes()[r];
            for (int c = 0; c < cfg.cols(); c++) {
                aliens.add(new Alien(type, c, startX + c * SPACING_X + (36 - type.getWidth()) / 2.0,
                        startY + r * SPACING_Y + (24 - type.getHeight()) / 2.0));
            }
        }
        total = aliens.size();
    }

    public List<Alien> getAliens() { return aliens; }
    public int alive() { return aliens.size(); }
    public int total() { return total; }
    public boolean isEmpty() { return aliens.isEmpty(); }
    /** Fotograma de animación actual (1 ó 2). */
    public int getFrame() { return ((int) animTimer) % 2 + 1; }

    /** Velocidad actual (px/s): base del nivel × dificultad × aceleración por enemigos eliminados. */
    public double getSpeed() {
        double killed = 1.0 - alive() / (double) total;
        return Math.min(340, cfg.baseSpeed() * speedMultiplier * speedScale * (1 + 2.6 * killed));
    }

    public void update(double dt) {
        if (aliens.isEmpty()) return;
        double speed = getSpeed();
        animTimer += dt * speed / 22.0;
        double dx = dir * speed * dt;
        double min = Double.MAX_VALUE, max = -Double.MAX_VALUE;
        for (Alien a : aliens) { min = Math.min(min, a.getX()); max = Math.max(max, a.getX() + a.getWidth()); }
        if ((dir > 0 && max + dx > GameConfig.WIDTH - GameConfig.FIELD_MARGIN)
                || (dir < 0 && min + dx < GameConfig.FIELD_MARGIN)) {
            dir = -dir;                                   // llegó al extremo: baja y cambia de sentido
            for (Alien a : aliens) a.moveBy(0, DROP);
        } else {
            for (Alien a : aliens) a.moveBy(dx, 0);
        }
        for (Alien a : aliens) a.update(dt);
    }

    /** Reduce (o aumenta) la velocidad de toda la formación; lo usa la mejora «campo de ralentización». */
    public void setSpeedScale(double s) { speedScale = s; }

    public void removeDead() { aliens.removeIf(a -> !a.isActive()); }

    /** Alienígena más bajo de cada columna: los únicos que pueden disparar. */
    public List<Alien> frontLine() {
        Map<Integer, Alien> front = new HashMap<>();
        for (Alien a : aliens) {
            Alien cur = front.get(a.getColumn());
            if (cur == null || a.getY() > cur.getY()) front.put(a.getColumn(), a);
        }
        return new ArrayList<>(front.values());
    }

    public double lowestBottom() {
        double b = 0;
        for (Alien a : aliens) b = Math.max(b, a.getY() + a.getHeight());
        return b;
    }
}

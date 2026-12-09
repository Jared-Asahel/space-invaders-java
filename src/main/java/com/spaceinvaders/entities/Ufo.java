package com.spaceinvaders.entities;

import com.spaceinvaders.config.GameConfig;

/** OVNI misterioso que cruza la parte superior; destruirlo da una bonificación variable. */
public class Ufo extends Entity {
    private static final int[] POINT_VALUES = {50, 100, 150, 300};
    private final double speed;
    private final int dir;
    private final int points;

    public Ufo(boolean fromLeft, int pointsIndex, double speed) {
        super(fromLeft ? -48 : GameConfig.WIDTH, GameConfig.HUD_HEIGHT + 14, 48, 21);
        this.dir = fromLeft ? 1 : -1;
        this.speed = speed;
        this.points = POINT_VALUES[Math.floorMod(pointsIndex, POINT_VALUES.length)];
    }

    public int getPoints() { return points; }

    @Override public void update(double dt) {
        x += dir * speed * dt;
        if (x > GameConfig.WIDTH + 2 || x < -width - 2) active = false;
    }
}

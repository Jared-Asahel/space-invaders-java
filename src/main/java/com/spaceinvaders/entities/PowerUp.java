package com.spaceinvaders.entities;

import com.spaceinvaders.config.GameConfig;

/** Cápsula de bonus que cae lentamente; el jugador la recoge al tocarla. */
public class PowerUp extends Entity {
    public static final int SIZE = 33;
    private static final double FALL_SPEED = 95;
    private final PowerUpType type;
    private double age;

    public PowerUp(PowerUpType type, double x, double y) {
        super(x, y, SIZE, SIZE);
        this.type = type;
    }

    public PowerUpType getType() { return type; }
    public double getAge() { return age; }

    @Override public void update(double dt) {
        age += dt;
        y += FALL_SPEED * dt;
        if (y > GameConfig.GROUND_Y) active = false;      // si nadie la recoge, desaparece al llegar al suelo
    }
}

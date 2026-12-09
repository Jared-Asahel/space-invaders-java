package com.spaceinvaders.entities;

import com.spaceinvaders.config.GameConfig;

/** Satélite que hay que proteger en los objetivos «PROTEGE EL SATÉLITE»: deriva despacio; los disparos enemigos lo dañan, los propios lo atraviesan. */
public class Satellite extends Entity {
    public static final int MAX_HP = 6, WIDTH = 46, HEIGHT = 30, Y = 470;
    private int hp = MAX_HP;
    private double dir = 1, flash, age;

    public Satellite(double x) { super(x, Y, WIDTH, HEIGHT); }

    public int getHp() { return hp; }
    public double getFlash() { return flash; }
    public double getAge() { return age; }
    public boolean isDestroyed() { return hp <= 0; }

    /** Recibe un impacto. @return true si quedó destruido */
    public boolean hit() {
        if (hp <= 0) return true;
        hp--;
        flash = 0.25;
        if (hp <= 0) active = false;
        return hp <= 0;
    }

    @Override public void update(double dt) {
        age += dt;
        if (flash > 0) flash -= dt;
        if (hp <= 0) return;
        x += dir * 42 * dt;
        double min = 90, max = GameConfig.WIDTH - 90 - width;
        if (x > max) { x = max; dir = -1; } else if (x < min) { x = min; dir = 1; }
    }
}

package com.spaceinvaders.entities;

/** Generador enemigo del objetivo «DESTRUYE LOS GENERADORES»: estático, con vida propia; los disparos del jugador lo dañan. */
public class Generator extends Entity {
    public static final int WIDTH = 44, HEIGHT = 46;
    private final int maxHp;
    private int hp;
    private double flash, age;

    public Generator(double x, double y, int maxHp) {
        super(x, y, WIDTH, HEIGHT);
        this.maxHp = this.hp = maxHp;
    }

    public int getHp() { return hp; }
    public int getMaxHp() { return maxHp; }
    public double getFlash() { return flash; }
    public double getAge() { return age; }
    public boolean isDestroyed() { return hp <= 0; }

    /** @return true si quedó destruido con este impacto */
    public boolean hit(int damage) {
        if (hp <= 0) return false;
        hp = Math.max(0, hp - damage);
        flash = 0.12;
        if (hp <= 0) { active = false; return true; }
        return false;
    }

    @Override public void update(double dt) { age += dt; if (flash > 0) flash -= dt; }
}

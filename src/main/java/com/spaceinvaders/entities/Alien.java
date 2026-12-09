package com.spaceinvaders.entities;

/** Alienígena individual. Su movimiento en bloque lo coordina {@code AlienFormation}. */
public class Alien extends Entity {
    private final AlienType type;
    private final int column;
    private int hp;
    private double flash;       // destello visual tras recibir un impacto sin morir

    public Alien(AlienType type, int column, double x, double y) {
        super(x, y, type.getWidth(), type.getHeight());
        this.type = type; this.column = column; this.hp = type.getHp();
    }

    public AlienType getType() { return type; }
    public int getColumn() { return column; }
    public int getHp() { return hp; }
    public int getPoints() { return type.getPoints(); }
    public double getFlash() { return flash; }
    public void moveBy(double dx, double dy) { x += dx; y += dy; }

    /** Recibe un impacto. @return true si el alienígena fue destruido. */
    public boolean hit() {
        hp--;
        if (hp <= 0) { active = false; return true; }
        flash = 0.15;
        return false;
    }

    /** Nombre del archivo de sprite para el fotograma de animación indicado (1 ó 2). */
    public String getSpriteName(int frame) {
        boolean damaged = type == AlienType.ARMORED && hp < type.getHp();
        return "/images/" + (damaged ? "armored_damaged" : type.getSprite()) + "_" + frame + ".png";
    }

    @Override public void update(double dt) { if (flash > 0) flash -= dt; }
}

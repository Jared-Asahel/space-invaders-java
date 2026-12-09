package com.spaceinvaders.entities;

/** Tipos de alienígena: diseño, puntos que otorgan y resistencia (puntos de vida). */
public enum AlienType {
    SQUID("squid", 30, 1, 24, 24),
    CRAB("crab", 20, 1, 33, 24),
    OCTOPUS("octopus", 10, 1, 36, 24),
    ARMORED("armored", 50, 2, 33, 24);      // blindado: necesita 2 impactos

    private final String sprite;
    private final int points, hp, width, height;

    AlienType(String sprite, int points, int hp, int width, int height) {
        this.sprite = sprite; this.points = points; this.hp = hp; this.width = width; this.height = height;
    }
    public String getSprite() { return sprite; }
    public int getPoints() { return points; }
    public int getHp() { return hp; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
}

package com.spaceinvaders.config;

/**
 * Niveles de dificultad seleccionables en Opciones. Cada uno modifica el número de vidas,
 * la velocidad de los alienígenas y la frecuencia de sus disparos.
 */
public enum Difficulty {
    FACIL("FÁCIL", 5, 0.80, 1.35, 0.80, 1.00),
    NORMAL("NORMAL", 3, 1.00, 1.00, 1.00, 1.00),
    DIFICIL("DIFÍCIL", 2, 1.25, 0.75, 1.20, 1.25);

    private final String label;
    private final int lives;
    private final double speedMultiplier;
    private final double fireIntervalMultiplier;
    private final double bossHpMultiplier;
    private final double dropMultiplier;

    Difficulty(String label, int lives, double speedMultiplier, double fireIntervalMultiplier, double bossHpMultiplier, double dropMultiplier) {
        this.bossHpMultiplier = bossHpMultiplier;
        this.dropMultiplier = dropMultiplier;
        this.label = label;
        this.lives = lives;
        this.speedMultiplier = speedMultiplier;
        this.fireIntervalMultiplier = fireIntervalMultiplier;
    }

    public int getLives() { return lives; }
    public double getSpeedMultiplier() { return speedMultiplier; }
    /** Multiplicador del intervalo entre disparos enemigos (mayor = disparan menos). */
    public double getFireIntervalMultiplier() { return fireIntervalMultiplier; }
    /** Multiplicador de la vida de los jefes (fácil: menos; difícil: más). */
    public double getBossHpMultiplier() { return bossHpMultiplier; }
    /** Multiplicador de la frecuencia de cápsulas: en difícil caen más para compensar el mayor peligro. */
    public double getDropMultiplier() { return dropMultiplier; }
    @Override public String toString() { return label; }
}

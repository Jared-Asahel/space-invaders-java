package com.spaceinvaders.config;

/** Constantes globales del juego: dimensiones, rutas de datos y parámetros de equilibrio. */
public final class GameConfig {
    private GameConfig() { }

    public static final String TITLE = "SPACE INVADERS CU2";
    public static final int WIDTH = 800;
    public static final int HEIGHT = 720;
    public static final int HUD_HEIGHT = 56;
    public static final int GROUND_Y = 672;          // línea del suelo
    public static final int PLAYER_Y = 622;          // parte superior de la nave
    public static final int SHIELD_Y = 530;
    public static final int SHIELD_COUNT = 4;
    public static final int FIELD_MARGIN = 18;       // margen lateral para aliens

    /** Campaña: oleadas normales por sector; después viene el jefe (etapa nº 6 del sector). */
    public static final int WAVES_PER_SECTOR = 5;
    public static final int STAGES_PER_SECTOR = WAVES_PER_SECTOR + 1;
    /** Cargas máximas de bomba por jugador y reparaciones de vida que pueden caer por sector. */
    public static final int MAX_BOMBS = 3;
    public static final int LIFE_DROPS_PER_SECTOR = 2;
    /** La campaña tiene 4 sectores; el 4.º termina con el jefe final único (Leviatán). Después empieza el modo infinito (sector 5+). */
    public static final int CAMPAIGN_SECTORS = 4;

    public static final int MAX_LIVES = 5;           // tope de vidas por jugador (vida extra)
    public static final String DATA_FILE = "spaceinvaders.dat";
    public static final int MAX_SCORES = 10;
    public static final int MIN_NAME = 2;
    public static final int MAX_NAME = 12;
    public static final String DEFAULT_NAME = "PILOTO";

    public static final double UFO_POINTS_MIN_DELAY = 14.0;
    public static final double UFO_POINTS_MAX_DELAY = 30.0;
}

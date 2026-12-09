package com.spaceinvaders.game;

import com.spaceinvaders.config.GameConfig;

/**
 * Resultado de una partida terminada.
 * @param level nivel alcanzado (cada sector tiene 5 oleadas + el jefe = 6 niveles)
 * @param playerScores puntos aportados por cada jugador (la puntuación total es compartida)
 * @param sector sector alcanzado de la campaña
 * @param campaignComplete true si se derrotó al jefe final (la partida pudo seguir en modo infinito)
 */
public record GameResult(int score, int level, boolean newRecord, int players, int[] playerScores, int sector, boolean campaignComplete) {
    public GameResult(int score, int level, boolean newRecord, int players, int[] playerScores, int sector) {
        this(score, level, newRecord, players, playerScores, sector, false);
    }
    public GameResult(int score, int level, boolean newRecord, int players, int[] playerScores) {
        this(score, level, newRecord, players, playerScores, (Math.max(1, level) - 1) / GameConfig.STAGES_PER_SECTOR + 1, false);
    }
    public GameResult(int score, int level, boolean newRecord) { this(score, level, newRecord, 1, new int[]{score}); }
}

package com.spaceinvaders.game;

import java.util.List;

/**
 * Resumen que se muestra al terminar una oleada: enemigos eliminados, puntos ganados y poderes obtenidos, y el resultado del objetivo
 * (p. ej. «SATÉLITE A SALVO» con su bonus).
 */
public record WaveSummary(int sector, int wave, int kills, int points, int bonus, List<String> powerUps, ObjectiveType objective, boolean objectiveOk, int objectiveBonus) {
    public WaveSummary(int sector, int wave, int kills, int points, int bonus, List<String> powerUps) {
        this(sector, wave, kills, points, bonus, powerUps, ObjectiveType.ELIMINATE, true, 0);
    }
}

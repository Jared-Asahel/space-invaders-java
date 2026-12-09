package com.spaceinvaders.game;

import java.util.List;

/**
 * Evaluación de un sector: precisión (aciertos/disparos), tiempo, vidas perdidas/restantes y puntuación por
 * rango (S, A, B, C). Las medallas ganadas se listan aparte; {@code newMedals} las marca como nuevas respecto al historial.
 */
public record SectorEvaluation(int sector, int accuracyPct, int shots, int hits, int seconds, int parSeconds, int livesLost, int livesLeft,
                               int points, String rank, int rankBonus, List<Medal> medals, int objectivesDone, int objectivesTotal) {
    public static String rankFor(int points) { return points >= 88 ? "S" : points >= 72 ? "A" : points >= 52 ? "B" : "C"; }
    public static int bonusFor(String rank) { return switch (rank) { case "S" -> 3000; case "A" -> 1800; case "B" -> 800; default -> 0; }; }
    /** Orden de rangos para conservar el mejor: S > A > B > C. */
    public static int rankValue(String rank) { return switch (rank == null ? "" : rank) { case "S" -> 4; case "A" -> 3; case "B" -> 2; case "C" -> 1; default -> 0; }; }
}

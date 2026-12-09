package com.spaceinvaders.game;

import java.util.List;

/**
 * Pantalla de victoria de sector: jefe vencido, puntos, recompensas y evaluación (rango, precisión, tiempo, vidas, medallas).
 * {@code campaignComplete} marca la conclusión de la campaña (tras el jefe final); {@code previousBestRank} es el mejor rango anterior del sector.
 */
public record SectorReport(int sector, String bossName, int sectorScore, int bossPoints, int totalScore, List<String> rewards,
                           SectorEvaluation evaluation, List<Medal> newMedals, boolean campaignComplete, String previousBestRank) {
    public SectorReport(int sector, String bossName, int sectorScore, int bossPoints, int totalScore, List<String> rewards) {
        this(sector, bossName, sectorScore, bossPoints, totalScore, rewards, null, List.of(), false, null);
    }
}

package com.spaceinvaders.persistence;

import com.spaceinvaders.config.GameSettings;
import java.io.Serializable;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Contenedor raíz de todo lo que se persiste: récord histórico, tabla de mejores
 * puntuaciones, última partida y configuración. Se guarda completo con un único
 * {@code ObjectOutputStream.writeObject(...)}.
 */
public class GameData implements Serializable {
    private static final long serialVersionUID = 1L;
    /** Versión del formato; si cambia, los archivos antiguos se consideran incompatibles. */
    public static final int FORMAT_VERSION = 2;

    private int formatVersion = FORMAT_VERSION;   // no final: evita que javac inserte la constante y anule la comprobación
    private int highScore;
    private String lastPlayerName = "";
    private int lastScore;
    private int lastLevel = 1;
    /** Progreso de la campaña (campos nuevos: valen 0 en archivos anteriores). Solo se guarda el mejor avance, no la partida en curso. */
    private int bestSector, bestLevel, lastSector;
    /** Evaluaciones (fase 4): mejor rango S/A/B/C por sector, medallas ganadas (por nombre) y campañas completadas. Nulos en archivos anteriores. */
    private HashMap<Integer, String> sectorRanks;
    private HashSet<String> medals;
    private int campaignsCompleted;
    private ArrayList<ScoreEntry> topScores = new ArrayList<>();
    private GameSettings settings = new GameSettings();

    public int getFormatVersion() { return formatVersion; }
    public int getHighScore() { return highScore; }
    public void setHighScore(int highScore) { this.highScore = highScore; }
    public String getLastPlayerName() { return lastPlayerName; }
    public void setLastPlayerName(String n) { this.lastPlayerName = n; }
    public int getLastScore() { return lastScore; }
    public void setLastScore(int s) { this.lastScore = s; }
    public int getLastLevel() { return lastLevel; }
    public void setLastLevel(int l) { this.lastLevel = l; }
    public int getBestSector() { return bestSector; }
    public int getBestLevel() { return bestLevel; }
    public int getLastSector() { return lastSector; }
    public void clearProgress() { bestSector = 0; bestLevel = 0; lastSector = 0; sectorRanks = null; medals = null; campaignsCompleted = 0; }
    public Map<Integer, String> getSectorRanks() { if (sectorRanks == null) sectorRanks = new HashMap<>(); return sectorRanks; }
    public Set<String> getMedals() { if (medals == null) medals = new HashSet<>(); return medals; }
    public int getCampaignsCompleted() { return campaignsCompleted; }
    public void addCampaignCompleted() { campaignsCompleted++; }
    public void setLastSector(int s) { this.lastSector = s; }
    /** Registra el avance de una partida; conserva el mejor sector/nivel alcanzado. */
    public void recordProgress(int sector, int level) {
        if (sector > bestSector) { bestSector = sector; bestLevel = level; }
        else if (sector == bestSector && level > bestLevel) bestLevel = level;
    }
    public List<ScoreEntry> getTopScores() { return topScores; }
    public GameSettings getSettings() { return settings; }
    public void setSettings(GameSettings settings) { this.settings = settings; }

    /**
     * Repara datos incoherentes tras la lectura (listas nulas, registros inválidos,
     * valores negativos). Devuelve true si tuvo que corregir algo.
     */
    public boolean sanitize() {
        boolean fixed = false;
        if (topScores == null) { topScores = new ArrayList<>(); fixed = true; }
        if (topScores.removeIf(e -> e == null || !e.isValid())) fixed = true;
        if (highScore < 0) { highScore = 0; fixed = true; }
        if (lastLevel < 1) { lastLevel = 1; fixed = true; }
        if (bestSector < 0 || bestLevel < 0 || lastSector < 0) { bestSector = Math.max(0, bestSector); bestLevel = Math.max(0, bestLevel); lastSector = Math.max(0, lastSector); fixed = true; }
        if (sectorRanks == null) sectorRanks = new HashMap<>();
        if (medals == null) medals = new HashSet<>();
        sectorRanks.values().removeIf(r -> r == null || !r.matches("[SABC]"));
        if (campaignsCompleted < 0) { campaignsCompleted = 0; fixed = true; }
        if (lastPlayerName == null) { lastPlayerName = ""; fixed = true; }
        if (settings == null) { settings = new GameSettings(); fixed = true; }
        try {
            settings.validate();
        } catch (RuntimeException ex) {            // InvalidGameConfigurationException
            settings = new GameSettings();
            fixed = true;
        }
        return fixed;
    }
}

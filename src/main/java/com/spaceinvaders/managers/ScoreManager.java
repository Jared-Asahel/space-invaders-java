package com.spaceinvaders.managers;

import com.spaceinvaders.config.GameConfig;
import com.spaceinvaders.config.GameSettings;
import com.spaceinvaders.exceptions.InvalidPlayerNameException;
import com.spaceinvaders.exceptions.ScorePersistenceException;
import com.spaceinvaders.persistence.DataRepository;
import com.spaceinvaders.persistence.GameData;
import com.spaceinvaders.persistence.ScoreEntry;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/**
 * Lógica de puntuaciones y preferencias. Mantiene en memoria el {@link GameData} y delega en
 * {@link DataRepository} cada vez que algo debe persistir. La GUI sólo habla con esta clase.
 */
public class ScoreManager {
    private final DataRepository repository;
    private final GameData data;
    private final String startupWarning;

    /** Carga los datos al crear el manager (arranque del juego). Nunca falla: usa valores por defecto. */
    public ScoreManager(DataRepository repository) {
        this.repository = repository;
        this.data = repository.load();
        this.startupWarning = repository.getLastWarning();
    }

    public String getStartupWarning() { return startupWarning; }
    /** Ruta del archivo donde se persisten los datos. */
    public java.nio.file.Path getDataFile() { return repository.getFile(); }
    public int getHighScore() { return data.getHighScore(); }
    public GameSettings getSettings() { return data.getSettings(); }
    public int getLastScore() { return data.getLastScore(); }
    public int getLastLevel() { return data.getLastLevel(); }
    /** Mejor sector de la campaña alcanzado (0 si nunca se jugó con esta versión). */
    public int getBestSector() { return data.getBestSector(); }
    public int getBestLevel() { return data.getBestLevel(); }
    public int getLastSector() { return data.getLastSector(); }
    public int getCampaignsCompleted() { return data.getCampaignsCompleted(); }
    /** Mejor rango (S/A/B/C) conseguido en cada sector. */
    public java.util.Map<Integer, String> getSectorRanks() { return new java.util.TreeMap<>(data.getSectorRanks()); }
    /** Medallas ganadas hasta ahora. */
    public java.util.Set<com.spaceinvaders.game.Medal> getMedals() {
        java.util.Set<com.spaceinvaders.game.Medal> s = java.util.EnumSet.noneOf(com.spaceinvaders.game.Medal.class);
        for (String n : data.getMedals()) { try { s.add(com.spaceinvaders.game.Medal.valueOf(n)); } catch (IllegalArgumentException ignored) { } }
        return s;
    }

    /** Guarda la evaluación de un sector: conserva el mejor rango y acumula las medallas. @return las medallas que eran nuevas */
    public java.util.List<com.spaceinvaders.game.Medal> recordSector(com.spaceinvaders.game.SectorEvaluation ev, boolean campaignComplete) throws ScorePersistenceException {
        java.util.List<com.spaceinvaders.game.Medal> fresh = new java.util.ArrayList<>();
        String prev = data.getSectorRanks().get(ev.sector());
        if (com.spaceinvaders.game.SectorEvaluation.rankValue(ev.rank()) > com.spaceinvaders.game.SectorEvaluation.rankValue(prev)) data.getSectorRanks().put(ev.sector(), ev.rank());
        for (com.spaceinvaders.game.Medal m : ev.medals()) if (data.getMedals().add(m.name())) fresh.add(m);
        if (campaignComplete) data.addCampaignCompleted();
        repository.save(data);
        return fresh;
    }

    public String getPlayerName() {
        String n = data.getLastPlayerName();
        return (n == null || n.isBlank()) ? GameConfig.DEFAULT_NAME : n;
    }

    public List<ScoreEntry> getTopScores() { return Collections.unmodifiableList(new ArrayList<>(data.getTopScores())); }

    /** Nombre del dueño del récord histórico (primer lugar de la tabla) o cadena vacía. */
    public String getHighScoreOwner() {
        List<ScoreEntry> t = data.getTopScores();
        return t.isEmpty() ? "" : t.get(0).getPlayerName();
    }

    public boolean isNewRecord(int score) { return score > 0 && score > data.getHighScore(); }

    /** Registra el final de una partida: actualiza último resultado y récord histórico, y persiste. */
    public void recordGameEnd(int score, int level) throws ScorePersistenceException {
        recordGameEnd(score, level, LevelManager.sectorOfLevel(level));
    }

    /** Igual, indicando el sector alcanzado: se conserva el mejor avance de la campaña. */
    public void recordGameEnd(int score, int level, int sector) throws ScorePersistenceException {
        data.setLastScore(score);
        data.setLastLevel(level);
        data.setLastSector(sector);
        data.recordProgress(sector, level);
        if (score > data.getHighScore()) data.setHighScore(score);
        repository.save(data);
    }

    /**
     * Añade una puntuación a la tabla de mejores resultados.
     * @throws InvalidPlayerNameException si el nombre no es válido (no se modifica nada)
     * @throws ScorePersistenceException si no se pudo escribir en disco (el dato queda en memoria)
     */
    public ScoreEntry submitScore(String rawName, int score, int level) throws InvalidPlayerNameException, ScorePersistenceException {
        return submitScore(rawName, score, level, 1);
    }

    /** Igual que {@link #submitScore(String, int, int)} indicando si la partida fue de 1 ó 2 jugadores. */
    public ScoreEntry submitScore(String rawName, int score, int level, int players) throws InvalidPlayerNameException, ScorePersistenceException {
        return submitScore(rawName, score, level, players, LevelManager.sectorOfLevel(level));
    }

    /** Igual, guardando también el sector de la campaña alcanzado (se muestra en la tabla de récords). */
    public ScoreEntry submitScore(String rawName, int score, int level, int players, int sector) throws InvalidPlayerNameException, ScorePersistenceException {
        return submitScore(rawName, score, level, players, sector, false);
    }

    /** Igual, marcando si la partida completó la campaña (derrotó al jefe final). */
    public ScoreEntry submitScore(String rawName, int score, int level, int players, int sector, boolean completed) throws InvalidPlayerNameException, ScorePersistenceException {
        String name = NameValidator.validate(rawName);          // puede lanzar antes de tocar los datos
        ScoreEntry entry = new ScoreEntry(name, score, level, LocalDateTime.now(), players, sector, completed);
        List<ScoreEntry> table = data.getTopScores();
        table.add(entry);
        Collections.sort(table);
        while (table.size() > GameConfig.MAX_SCORES) table.remove(table.size() - 1);
        if (score > data.getHighScore()) data.setHighScore(score);
        data.setLastPlayerName(name);
        repository.save(data);
        return entry;
    }

    /** Guarda la configuración (y opcionalmente el nombre por defecto) tras validarla. */
    public void updateSettings(GameSettings newSettings, String rawName) throws InvalidPlayerNameException, ScorePersistenceException {
        String name = NameValidator.validate(rawName);
        newSettings.validate();                                  // InvalidGameConfigurationException (no comprobada)
        data.setSettings(newSettings);
        data.setLastPlayerName(name);
        repository.save(data);
    }

    /** Borra la tabla de récords, el récord histórico y el mejor avance de la campaña. */
    public void clearScores() throws ScorePersistenceException {
        data.getTopScores().clear();
        data.setHighScore(0);
        data.clearProgress();
        repository.save(data);
    }
}

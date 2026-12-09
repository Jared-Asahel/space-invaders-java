package com.spaceinvaders.persistence;

import java.io.Serializable;
import java.time.LocalDateTime;

/** Registro de una partida en la tabla de mejores puntuaciones (nombre, puntos, nivel y fecha). */
public class ScoreEntry implements Serializable, Comparable<ScoreEntry> {
    private static final long serialVersionUID = 1L;

    private final String playerName;
    private final int score;
    private final int level;
    private final LocalDateTime date;
    /** 1 = un jugador, 2 = cooperativo. Vale 0 en los registros de la versión anterior (se interpreta como 1). */
    private final int players;
    /** Sector de la campaña alcanzado. Vale 0 en los registros anteriores a la campaña (se muestra como «—»). */
    private final int sector;
    /** true si esa partida derrotó al jefe final (campaña completada). Falso en registros anteriores. */
    private final boolean completed;

    public ScoreEntry(String playerName, int score, int level, LocalDateTime date) {
        this(playerName, score, level, date, 1);
    }

    public ScoreEntry(String playerName, int score, int level, LocalDateTime date, int players) {
        this(playerName, score, level, date, players, 0);
    }

    public ScoreEntry(String playerName, int score, int level, LocalDateTime date, int players, int sector) {
        this(playerName, score, level, date, players, sector, false);
    }

    public ScoreEntry(String playerName, int score, int level, LocalDateTime date, int players, int sector, boolean completed) {
        this.completed = completed;
        this.playerName = playerName;
        this.score = score;
        this.level = level;
        this.date = date;
        this.players = players;
        this.sector = sector;
    }

    public String getPlayerName() { return playerName; }
    public int getScore() { return score; }
    public int getLevel() { return level; }
    public LocalDateTime getDate() { return date; }
    public int getPlayers() { return players == 2 ? 2 : 1; }
    /** Sector alcanzado, o 0 si el registro es de una versión sin campaña. */
    public int getSector() { return Math.max(0, sector); }
    public boolean isCompleted() { return completed; }

    /** Orden descendente por puntuación; a igualdad, el más reciente primero. */
    @Override public int compareTo(ScoreEntry o) {
        int c = Integer.compare(o.score, score);
        return c != 0 ? c : o.date.compareTo(date);
    }

    /** Un registro es válido si todos sus campos son coherentes (se usa al cargar el archivo). */
    boolean isValid() {
        return playerName != null && !playerName.isBlank() && score >= 0 && level >= 1 && date != null;
    }
}

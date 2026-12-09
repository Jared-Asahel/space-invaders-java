package com.spaceinvaders.config;

import com.spaceinvaders.exceptions.InvalidGameConfigurationException;
import java.io.Serializable;

/**
 * Preferencias del usuario: efectos y música (activables y con volumen independiente) y dificultad.
 * Es {@link Serializable} y forma parte de los datos guardados en disco. Los setters validan y lanzan
 * {@link InvalidGameConfigurationException} (no comprobada) ante valores imposibles.
 * <p>Compatibilidad: {@code musicVolume} es un {@code Integer} que vale {@code null} en los archivos
 * guardados por la versión anterior; en ese caso se usa el valor por defecto.</p>
 */
public class GameSettings implements Serializable {
    private static final long serialVersionUID = 1L;
    public static final int DEFAULT_MUSIC_VOLUME = 60;

    private boolean soundEnabled = true;       // efectos de sonido
    private boolean musicEnabled = true;
    private int volume = 80;                   // volumen de EFECTOS 0..100 (nombre histórico del campo)
    private Integer musicVolume = DEFAULT_MUSIC_VOLUME;
    private Difficulty difficulty = Difficulty.NORMAL;

    public boolean isSoundEnabled() { return soundEnabled; }
    public void setSoundEnabled(boolean soundEnabled) { this.soundEnabled = soundEnabled; }
    public boolean isMusicEnabled() { return musicEnabled; }
    public void setMusicEnabled(boolean musicEnabled) { this.musicEnabled = musicEnabled; }
    /** Volumen de los efectos (0..100). */
    public int getVolume() { return volume; }
    public int getEffectsVolume() { return volume; }
    public int getMusicVolume() { return musicVolume == null ? DEFAULT_MUSIC_VOLUME : musicVolume; }
    public Difficulty getDifficulty() { return difficulty; }

    /** @throws InvalidGameConfigurationException si el volumen no está entre 0 y 100 */
    public void setVolume(int volume) {
        requireVolume(volume, "de efectos");
        this.volume = volume;
    }

    /** @throws InvalidGameConfigurationException si el volumen no está entre 0 y 100 */
    public void setMusicVolume(int v) {
        requireVolume(v, "de música");
        this.musicVolume = v;
    }

    /** @throws InvalidGameConfigurationException si la dificultad es nula */
    public void setDifficulty(Difficulty difficulty) {
        if (difficulty == null) throw new InvalidGameConfigurationException("La dificultad no puede ser nula.");
        this.difficulty = difficulty;
    }

    private static void requireVolume(int v, String what) {
        if (v < 0 || v > 100) {
            throw new InvalidGameConfigurationException("El volumen " + what + " debe estar entre 0 y 100 (recibido: " + v + ").");
        }
    }

    /** Comprueba la coherencia de un objeto recién deserializado y rellena los campos nuevos si faltan. */
    public void validate() {
        requireVolume(volume, "de efectos");
        if (musicVolume == null) musicVolume = DEFAULT_MUSIC_VOLUME;
        requireVolume(musicVolume, "de música");
        if (difficulty == null) throw new InvalidGameConfigurationException("Dificultad guardada inválida.");
    }

    /** Copia independiente (la GUI edita una copia y sólo la aplica al pulsar GUARDAR). */
    public GameSettings copy() {
        GameSettings c = new GameSettings();
        c.soundEnabled = soundEnabled; c.musicEnabled = musicEnabled; c.volume = volume;
        c.musicVolume = getMusicVolume(); c.difficulty = difficulty;
        return c;
    }
}

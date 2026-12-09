package com.spaceinvaders.audio;

import com.spaceinvaders.config.GameSettings;
import com.spaceinvaders.exceptions.ResourceLoadingException;
import com.spaceinvaders.managers.ResourceManager;

import javax.sound.sampled.*;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.util.*;
import java.util.logging.Logger;

/**
 * Reproduce efectos y música con javax.sound. Es TOLERANTE A FALLOS: si un archivo falta, está dañado
 * o no existe dispositivo de audio, se registra el problema y el juego continúa en silencio.
 */
public class SoundManager {
    private static final Logger LOG = Logger.getLogger(SoundManager.class.getName());

    private final ResourceManager resources;
    private final Map<SoundEffect, Clip[]> clips = new EnumMap<>(SoundEffect.class);
    private final Map<SoundEffect, Integer> cursor = new EnumMap<>(SoundEffect.class);
    private final List<String> failed = new ArrayList<>();
    private GameSettings settings = new GameSettings();
    private boolean audioAvailable = true;
    private boolean musicDucked, musicRequested;
    private MusicMixer mixer;
    private MusicPlayer player;

    public SoundManager(ResourceManager resources) { this.resources = resources; }

    /** Carga todos los sonidos; los que fallen se omiten. */
    public void loadAll() {
        for (SoundEffect fx : SoundEffect.values()) {
            if (!audioAvailable) { failed.add(fx.getPath()); continue; }
            try {
                clips.put(fx, loadClips(fx));
            } catch (ResourceLoadingException e) {
                failed.add(fx.getPath());
                LOG.warning("Sonido omitido: " + e.getMessage());
            }
        }
        try {                                                    // la música adaptativa (capas sincronizadas) se carga aunque no haya dispositivo
            mixer = new MusicMixer(MusicLibrary.load(resources));
        } catch (ResourceLoadingException e) {
            failed.add(e.getResourcePath() == null ? "/sounds/music" : e.getResourcePath());
            LOG.warning("Música omitida: " + e.getMessage());
        }
        applyVolume();
    }

    private Clip[] loadClips(SoundEffect fx) throws ResourceLoadingException {
        byte[] data = resources.readBytes(fx.getPath());
        Clip[] pool = new Clip[fx.getCopies()];
        try {
            for (int i = 0; i < pool.length; i++) {
                try (AudioInputStream ais = AudioSystem.getAudioInputStream(new ByteArrayInputStream(data))) {
                    DataLine.Info info = new DataLine.Info(Clip.class, ais.getFormat());
                    if (!AudioSystem.isLineSupported(info)) {
                        audioAvailable = false;
                        throw new ResourceLoadingException("No hay dispositivo de audio disponible.", fx.getPath());
                    }
                    Clip clip = (Clip) AudioSystem.getLine(info);
                    clip.open(ais);
                    pool[i] = clip;
                }
            }
        } catch (UnsupportedAudioFileException | IOException e) {
            throw new ResourceLoadingException("Audio no válido: " + fx.getPath(), fx.getPath(), e);
        } catch (LineUnavailableException | IllegalArgumentException | SecurityException e) {
            audioAvailable = false;
            throw new ResourceLoadingException("Línea de audio no disponible: " + e.getMessage(), fx.getPath(), e);
        }
        return pool;
    }

    public boolean isAudioAvailable() { return audioAvailable; }
    public List<String> getFailedResources() { return Collections.unmodifiableList(failed); }
    public boolean isLoaded(SoundEffect fx) { return clips.containsKey(fx); }

    /** Aplica sonido/música/volumen desde la configuración (se llama al guardar Opciones). */
    public void applySettings(GameSettings s) {
        this.settings = s;
        applyVolume();
        updateMusicPlayback();
        if (!wouldPlay(SoundEffect.UFO)) stopUfo();
    }

    public void play(SoundEffect fx) {
        if (fx.isLoop() || !wouldPlay(fx)) return;
        Clip[] pool = clips.get(fx);
        if (pool == null) return;
        try {
            int i = cursor.merge(fx, 1, (a, b) -> (a + b) % pool.length);
            Clip c = pool[i % pool.length];
            c.stop(); c.setFramePosition(0); c.start();
        } catch (RuntimeException e) {
            LOG.fine("No se pudo reproducir " + fx + ": " + e.getMessage());
        }
    }

    // ------------------------------------------------------------ música adaptativa
    /** Empieza (o reanuda) la música; el tema lo decide {@link #setMusicState(MusicState)}. */
    public void startMusic() { musicRequested = true; updateMusicPlayback(); }
    public void stopMusic() { musicRequested = false; updateMusicPlayback(); }
    /** Dice qué música debe sonar (menú, combate con intensidad, jefe con fase…); las transiciones son suaves y sincronizadas. */
    public void setMusicState(MusicState s) { if (mixer != null) mixer.setState(s); }
    public MusicState getMusicState() { return mixer == null ? MusicState.SILENT : mixer.getState(); }
    /** El mezclador (para pruebas y diagnóstico); null si la música no pudo cargarse. */
    public MusicMixer getMusicMixer() { return mixer; }
    public boolean isMusicLoaded() { return mixer != null; }
    /** true si el hilo de audio de la música está sonando de verdad (hay dispositivo, música activada y reproducción solicitada). */
    public boolean isMusicPlaying() { return player != null && musicRequested && wouldPlayMusic(); }
    /** @return true si la música sonaría con la configuración actual (el dispositivo aparte). */
    public boolean wouldPlayMusic() { return settings.isMusicEnabled() && settings.getMusicVolume() > 0; }

    private void updateMusicPlayback() {
        if (mixer == null) return;
        applyMusicGain();
        boolean play = musicRequested && wouldPlayMusic();
        if (play && audioAvailable && player == null) {
            MusicPlayer p = new MusicPlayer(mixer);
            if (p.start()) player = p; else audioAvailable = false;
        }
        if (player != null) player.setPaused(!play);
    }

    private void applyMusicGain() {
        if (mixer != null) mixer.setMasterGain((float) (settings.getMusicVolume() / 100.0 * (musicDucked ? 0.35 : 1.0)));
    }
    public void startUfo() { if (wouldPlay(SoundEffect.UFO)) loop(SoundEffect.UFO); }
    public void stopUfo() { halt(SoundEffect.UFO); }

    private void loop(SoundEffect fx) {
        Clip[] pool = clips.get(fx);
        if (pool == null || pool[0].isRunning()) return;
        try { pool[0].setFramePosition(0); pool[0].loop(Clip.LOOP_CONTINUOUSLY); } catch (RuntimeException e) { LOG.fine(e.getMessage()); }
    }

    private void halt(SoundEffect fx) {
        Clip[] pool = clips.get(fx);
        if (pool != null && pool[0].isRunning()) pool[0].stop();
    }

    /** Atenúa la música (p. ej. durante la pausa) sin detenerla. */
    public void setMusicDucked(boolean ducked) { this.musicDucked = ducked; applyVolume(); }

    /** @return true si el efecto sonaría con la configuración actual (el dispositivo aparte). */
    public boolean wouldPlay(SoundEffect fx) { return settings.isSoundEnabled() && settings.getEffectsVolume() > 0; }

    private void applyVolume() {
        applyMusicGain();
        for (Map.Entry<SoundEffect, Clip[]> e : clips.entrySet()) {
            double rel = settings.getEffectsVolume() / 100.0;
            float db = (float) (20 * Math.log10(Math.max(0.0001, rel)));
            for (Clip c : e.getValue()) {
                try {
                    FloatControl gain = (FloatControl) c.getControl(FloatControl.Type.MASTER_GAIN);
                    gain.setValue(Math.max(gain.getMinimum(), Math.min(gain.getMaximum(), db)));
                } catch (IllegalArgumentException ignored) { /* el dispositivo no permite ajustar volumen */ }
            }
        }
    }

    /** Libera los recursos de audio al cerrar. */
    public void shutdown() {
        if (player != null) { player.stop(); player = null; }
        for (Clip[] pool : clips.values()) for (Clip c : pool) { try { c.stop(); c.close(); } catch (RuntimeException ignored) { } }
        clips.clear();
    }
}

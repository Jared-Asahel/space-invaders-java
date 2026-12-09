package com.spaceinvaders.audio;

import javax.sound.sampled.*;
import java.util.logging.Logger;

/** Hilo que lee del {@link MusicMixer} y escribe en una línea de audio. Si no hay dispositivo, {@link #start()} devuelve false y el juego sigue en silencio. */
final class MusicPlayer implements Runnable {
    private static final Logger LOG = Logger.getLogger(MusicPlayer.class.getName());
    private static final int BLOCK = 1024;

    private final MusicMixer mixer;
    private SourceDataLine line;
    private Thread thread;
    private volatile boolean running, paused = true;

    MusicPlayer(MusicMixer mixer) { this.mixer = mixer; }

    boolean start() {
        if (thread != null) return true;
        try {
            AudioFormat fmt = new AudioFormat(MusicMixer.SAMPLE_RATE, 16, 1, true, false);
            DataLine.Info info = new DataLine.Info(SourceDataLine.class, fmt);
            if (!AudioSystem.isLineSupported(info)) return false;
            line = (SourceDataLine) AudioSystem.getLine(info);
            line.open(fmt, BLOCK * 2 * 4);
            line.start();
        } catch (LineUnavailableException | IllegalArgumentException | SecurityException e) {
            LOG.warning("Música desactivada: " + e.getMessage());
            return false;
        }
        running = true;
        thread = new Thread(this, "musica-adaptativa");
        thread.setDaemon(true);
        thread.start();
        return true;
    }

    void setPaused(boolean p) { paused = p; }

    void stop() {
        running = false;
        if (thread != null) { try { thread.join(300); } catch (InterruptedException ignored) { Thread.currentThread().interrupt(); } thread = null; }
        if (line != null) { try { line.stop(); line.close(); } catch (RuntimeException ignored) { } line = null; }
    }

    @Override public void run() {
        float[] buf = new float[BLOCK];
        byte[] pcm = new byte[BLOCK * 2];
        while (running) {
            if (paused) { try { Thread.sleep(40); } catch (InterruptedException e) { return; } continue; }
            mixer.render(buf, BLOCK);
            for (int i = 0; i < BLOCK; i++) {
                int v = Math.round(Math.max(-1f, Math.min(1f, buf[i])) * 32767);
                pcm[2 * i] = (byte) v; pcm[2 * i + 1] = (byte) (v >> 8);
            }
            try { line.write(pcm, 0, pcm.length); } catch (RuntimeException e) { LOG.fine("Escritura de audio: " + e.getMessage()); return; }
        }
    }
}

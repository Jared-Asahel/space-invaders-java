package com.spaceinvaders.audio;

import com.spaceinvaders.exceptions.ResourceLoadingException;
import com.spaceinvaders.managers.ResourceManager;

import javax.sound.sampled.AudioFormat;
import javax.sound.sampled.AudioInputStream;
import javax.sound.sampled.AudioSystem;
import javax.sound.sampled.UnsupportedAudioFileException;
import java.io.ByteArrayInputStream;
import java.io.IOException;

/** Carga las capas de música desde los recursos (no necesita dispositivo de audio) y comprueba que todas las de un tema midan lo mismo. */
public final class MusicLibrary {
    private MusicLibrary() { }

    /** @return {@code [tema.ordinal()][capa][muestra]} en coma flotante (-1..1) */
    public static float[][][] load(ResourceManager res) throws ResourceLoadingException {
        MusicTheme[] themes = MusicTheme.values();
        float[][][] out = new float[themes.length][][];
        for (MusicTheme th : themes) {
            float[][] layers = new float[th.layers()][];
            for (int l = 0; l < th.layers(); l++) {
                String path = th.getStemPath(l);
                layers[l] = decode(res.readBytes(path), path);
                if (layers[l].length != th.loopSamples(MusicMixer.SAMPLE_RATE))
                    throw new ResourceLoadingException("La capa " + path + " no mide un bucle exacto (" + layers[l].length + " muestras)", path);
            }
            out[th.ordinal()] = layers;
        }
        return out;
    }

    static float[] decode(byte[] data, String path) throws ResourceLoadingException {
        try (AudioInputStream ais = AudioSystem.getAudioInputStream(new ByteArrayInputStream(data))) {
            AudioFormat f = ais.getFormat();
            if (f.getSampleSizeInBits() != 16 || f.getChannels() != 1 || (int) f.getSampleRate() != MusicMixer.SAMPLE_RATE || f.isBigEndian())
                throw new ResourceLoadingException("Formato de música no admitido (se espera mono, 16 bits, 22050 Hz): " + path, path);
            byte[] pcm = ais.readAllBytes();
            float[] s = new float[pcm.length / 2];
            for (int i = 0; i < s.length; i++) s[i] = ((short) ((pcm[2 * i + 1] << 8) | (pcm[2 * i] & 0xFF))) / 32768f;
            return s;
        } catch (UnsupportedAudioFileException | IOException e) {
            throw new ResourceLoadingException("Música no válida: " + path, path, e);
        }
    }
}

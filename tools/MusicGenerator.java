import javax.sound.sampled.*;
import java.io.*;
import java.nio.file.*;
import java.util.*;

/**
 * Genera la música adaptativa del juego como CAPAS (stems) sincronizadas: todas las capas de un tema comparten tempo
 * y longitud de bucle exacta (en muestras), de modo que el juego puede encenderlas y apagarlas sin perder la sincronía.
 * Uso: {@code java tools/MusicGenerator.java [carpeta_resources]} → escribe resources/sounds/music/*.wav
 * (mono, 16 bits, 22050 Hz). Los notas y patrones están en este archivo: es la «partitura» de cada tema.
 *
 * <ul>
 *   <li><b>MENU</b> (84 bpm, 4 compases, La menor): pad, arpegio suave, campanas.</li>
 *   <li><b>COMBATE</b> (140 bpm, 8 compases, Re menor): pad, bajo, batería, arpegio, melodía.</li>
 *   <li><b>JEFE</b> (150 bpm, 8 compases, Mi menor): coro, bajo, batería, melodía, percusión de doble tiempo.</li>
 * </ul>
 */
public class MusicGenerator {
    static final int SR = 22050;
    static Path dir;
    static final Random NOISE = new Random(7);

    interface Osc { double at(double cycles); }
    static final Osc SAW = c -> 2 * (c - Math.floor(c)) - 1;
    static final Osc SQUARE = c -> (c - Math.floor(c)) < 0.5 ? 1 : -1;
    static final Osc PULSE = c -> (c - Math.floor(c)) < 0.3 ? 1 : -1;
    static final Osc TRI = c -> 4 * Math.abs((c - Math.floor(c)) - 0.5) - 1;
    static final Osc SINE = c -> Math.sin(2 * Math.PI * c);
    static final Osc SAW2 = c -> (SAW.at(c) + SAW.at(c * 1.006) + SAW.at(c * 0.994)) / 3;   // tres voces desafinadas

    static double hz(double midi) { return 440 * Math.pow(2, (midi - 69) / 12.0); }

    /** Una capa: búfer circular de {@code n} muestras. Lo que se pasa del final se «enrolla» al principio (bucle sin cortes). */
    static class Track {
        final float[] buf; final double spb;      // muestras por pulso
        Track(int beats, double bpm) { spb = SR * 60.0 / bpm; buf = new float[(int) Math.round(beats * spb)]; }

        int at(double beat) { return (int) Math.round(beat * spb); }

        void add(int index, double v) { int n = buf.length; buf[((index % n) + n) % n] += (float) v; }

        /** Nota con ataque/relajación, filtro paso bajo de un polo y vibrato opcional. */
        void note(double beat, double beats, double midi, Osc osc, double amp, double attack, double release, double cutoff, double vibHz, double vibSemis) {
            int s0 = at(beat), hold = (int) Math.round(beats * spb), rel = (int) (release * SR), total = hold + rel;
            double f = hz(midi), phase = 0, lp = 0;
            double a = 1 - Math.exp(-2 * Math.PI * cutoff / SR);
            for (int i = 0; i < total; i++) {
                double t = i / (double) SR;
                double vib = vibHz > 0 ? Math.pow(2, vibSemis * Math.sin(2 * Math.PI * vibHz * t) / 12.0) : 1;
                phase += f * vib / SR;
                double env = Math.min(1, t / Math.max(attack, 1e-4));
                if (i > hold) env *= Math.max(0, 1 - (i - hold) / (double) rel);
                lp += a * (osc.at(phase) - lp);
                add(s0 + i, lp * env * amp);
            }
        }

        void kick(double beat, double amp) {
            int s0 = at(beat), n = (int) (0.28 * SR); double ph = 0;
            for (int i = 0; i < n; i++) {
                double t = i / (double) SR, f = 45 + 110 * Math.exp(-t * 28);
                ph += f / SR;
                add(s0 + i, (Math.sin(2 * Math.PI * ph) * Math.exp(-t * 11) + (t < 0.004 ? 0.4 : 0)) * amp);
            }
        }
        void snare(double beat, double amp) {
            int s0 = at(beat), n = (int) (0.22 * SR); double lp = 0, ph = 0;
            for (int i = 0; i < n; i++) {
                double t = i / (double) SR, x = NOISE.nextDouble() * 2 - 1;
                lp += 0.35 * (x - lp);
                ph += 190 / SR;
                add(s0 + i, ((x - lp) * 0.9 * Math.exp(-t * 20) + Math.sin(2 * Math.PI * ph) * 0.5 * Math.exp(-t * 28)) * amp);
            }
        }
        void hat(double beat, double amp, boolean open) {
            int s0 = at(beat), n = (int) ((open ? 0.2 : 0.05) * SR); double lp = 0;
            for (int i = 0; i < n; i++) {
                double t = i / (double) SR, x = NOISE.nextDouble() * 2 - 1;
                lp += 0.6 * (x - lp);
                add(s0 + i, (x - lp) * Math.exp(-t * (open ? 14 : 70)) * amp);
            }
        }
        void tom(double beat, double midi, double amp) {
            int s0 = at(beat), n = (int) (0.3 * SR); double ph = 0, f0 = hz(midi);
            for (int i = 0; i < n; i++) {
                double t = i / (double) SR;
                ph += (f0 * (1 + 0.6 * Math.exp(-t * 25))) / SR;
                add(s0 + i, Math.sin(2 * Math.PI * ph) * Math.exp(-t * 12) * amp);
            }
        }
        void crash(double beat, double amp) {
            int s0 = at(beat), n = (int) (1.2 * SR); double lp = 0;
            for (int i = 0; i < n; i++) {
                double t = i / (double) SR, x = NOISE.nextDouble() * 2 - 1;
                lp += 0.5 * (x - lp);
                add(s0 + i, (x - lp) * Math.exp(-t * 3.2) * amp);
            }
        }
        /** Voz de coro: senoides con vibrato y octava superior suave. */
        void choir(double beat, double beats, double midi, double amp) {
            int s0 = at(beat), hold = (int) Math.round(beats * spb), rel = (int) (0.6 * SR), total = hold + rel;
            double f = hz(midi), p1 = 0, p2 = 0, p3 = 0;
            for (int i = 0; i < total; i++) {
                double t = i / (double) SR, vib = 1 + 0.004 * Math.sin(2 * Math.PI * 5.2 * t);
                p1 += f * vib / SR; p2 += f * 2.003 * vib / SR; p3 += f * 3.01 * vib / SR;
                double env = Math.min(1, t / 0.7); if (i > hold) env *= Math.max(0, 1 - (i - hold) / (double) rel);
                add(s0 + i, (Math.sin(2 * Math.PI * p1) * 0.6 + Math.sin(2 * Math.PI * p2) * 0.25 + Math.sin(2 * Math.PI * p3) * 0.1) * env * amp);
            }
        }

        void save(String name, double peak) throws IOException {
            double max = 1e-9;
            for (float v : buf) max = Math.max(max, Math.abs(v));
            byte[] pcm = new byte[buf.length * 2];
            for (int i = 0; i < buf.length; i++) {
                int v = (int) Math.round(buf[i] / max * peak * 32767);
                pcm[2 * i] = (byte) (v & 0xFF); pcm[2 * i + 1] = (byte) ((v >> 8) & 0xFF);
            }
            AudioFormat fmt = new AudioFormat(SR, 16, 1, true, false);
            try (AudioInputStream ais = new AudioInputStream(new ByteArrayInputStream(pcm), fmt, buf.length)) {
                AudioSystem.write(ais, AudioFileFormat.Type.WAVE, dir.resolve(name).toFile());
            }
            System.out.println("  " + name + "  " + buf.length + " muestras (" + String.format("%.2f", buf.length / (double) SR) + " s)");
        }
    }

    public static void main(String[] args) throws Exception {
        Path root = Paths.get(args.length > 0 ? args[0] : "resources");
        dir = root.resolve("sounds").resolve("music");
        Files.createDirectories(dir);
        menu(); combat(); boss();
    }

    // ------------------------------------------------------------------ MENÚ: La menor, 84 bpm, 4 compases
    static void menu() throws IOException {
        System.out.println("MENU");
        int[][] chords = {{57, 60, 64}, {53, 57, 60}, {60, 64, 67}, {55, 59, 62}};      // Am F C G
        Track pad = new Track(16, 84), arp = new Track(16, 84), bell = new Track(16, 84);
        for (int b = 0; b < 4; b++) {
            for (int m : chords[b]) {
                pad.note(b * 4, 4, m, TRI, 0.5, 1.0, 1.2, 1100, 0.3, 0.06);
                pad.note(b * 4, 4, m - 12, SINE, 0.5, 1.2, 1.2, 600, 0, 0);
            }
            for (int i = 0; i < 8; i++) {
                int m = chords[b][new int[]{0, 1, 2, 1, 0, 2, 1, 2}[i]] + 12;
                arp.note(b * 4 + i * 0.5, 0.45, m, TRI, 0.7, 0.004, 0.5, 2600, 0, 0);
            }
        }
        int[][] mel = {{0, 2, 81}, {2, 2, 84}, {4, 2, 77}, {6, 2, 81}, {8, 2, 79}, {10, 2, 76}, {12, 2, 74}, {14, 2, 83}};
        for (int[] n : mel) {
            bell.note(n[0], n[1], n[2], SINE, 0.8, 0.003, 1.6, 6000, 0, 0);
            bell.note(n[0], n[1], n[2] + 12, SINE, 0.25, 0.003, 1.0, 8000, 0, 0);
        }
        pad.save("menu_pad.wav", 0.55); arp.save("menu_arp.wav", 0.45); bell.save("menu_bell.wav", 0.45);
    }

    // ------------------------------------------------------------------ COMBATE: Re menor, 140 bpm, 8 compases
    static void combat() throws IOException {
        System.out.println("COMBATE");
        int[][] chords = {{50, 53, 57}, {46, 50, 53}, {53, 57, 60}, {48, 52, 55}, {50, 53, 57}, {46, 50, 53}, {48, 52, 55}, {45, 49, 52}};   // Dm Bb F C Dm Bb C A
        Track pad = new Track(32, 140), bass = new Track(32, 140), drums = new Track(32, 140), arp = new Track(32, 140), lead = new Track(32, 140);
        for (int b = 0; b < 8; b++) {
            double t0 = b * 4;
            for (int m : chords[b]) pad.note(t0, 4, m + 12, SAW2, 0.5, 0.25, 0.6, 1000, 0, 0);
            int root = chords[b][0] - 12;
            int[] pat = {0, 0, 12, 0, 0, 0, 12, b == 7 ? 7 : 0};
            for (int i = 0; i < 8; i++) bass.note(t0 + i * 0.5, 0.42, root + pat[i], PULSE, 0.9, 0.004, 0.07, 700, 0, 0);
            // batería
            drums.kick(t0, 1.0); drums.kick(t0 + 2, 0.95);
            if (b % 2 == 1) drums.kick(t0 + 1.5, 0.8);
            drums.snare(t0 + 1, 0.8); drums.snare(t0 + 3, 0.8);
            for (int i = 0; i < 8; i++) drums.hat(t0 + i * 0.5, i % 2 == 1 ? 0.55 : 0.35, false);
            if (b % 2 == 1) drums.hat(t0 + 3.5, 0.5, true);
            if (b == 7) for (double q : new double[]{3, 3.25, 3.5, 3.75}) drums.snare(t0 + q, 0.55);
            // arpegio
            for (int i = 0; i < 8; i++) {
                int m = chords[b][new int[]{0, 1, 2, 1, 0, 1, 2, 1}[i]] + 24;
                arp.note(t0 + i * 0.5, 0.35, m, SQUARE, 0.55, 0.003, 0.12, 2800, 0, 0);
            }
        }
        double[][] mel = {
                {0, 1, 74}, {1, 1, 77}, {2, 2, 81},                       // c1
                {4, 1, 79}, {5, 1, 77}, {6, 2, 74},                       // c2
                {8, 1, 72}, {9, 1, 77}, {10, 1, 81}, {11, 1, 84},         // c3
                {12, 1, 79}, {13, 1, 76}, {14, 2, 79},                    // c4
                {16, 1, 74}, {17, 1, 77}, {18, 1, 81}, {19, 1, 86},       // c5
                {20, 1, 84}, {21, 1, 82}, {22, 2, 81},                    // c6
                {24, 1, 79}, {25, 1, 81}, {26, 1, 82}, {27, 1, 84},       // c7
                {28, 1, 81}, {29, 1, 85}, {30, 2, 88}};                   // c8
        for (double[] n : mel) lead.note(n[0], n[1] * 0.95, n[2], SAW2, 0.8, 0.02, 0.18, 3600, 5.5, 0.18);
        pad.save("combat_pad.wav", 0.5); bass.save("combat_bass.wav", 0.6); drums.save("combat_drums.wav", 0.6);
        arp.save("combat_arp.wav", 0.45); lead.save("combat_lead.wav", 0.5);
    }

    // ------------------------------------------------------------------ JEFE: Mi menor, 150 bpm, 8 compases
    static void boss() throws IOException {
        System.out.println("JEFE");
        int[][] chords = {{52, 55, 59}, {48, 52, 55}, {57, 60, 64}, {47, 51, 54, 57}, {52, 55, 59}, {48, 52, 55}, {50, 54, 57}, {47, 51, 54, 57}};   // Em C Am B7 Em C D B7
        int[] roots = {40, 36, 33, 35, 40, 36, 38, 35};
        Track pad = new Track(32, 150), bass = new Track(32, 150), drums = new Track(32, 150), lead = new Track(32, 150), perc = new Track(32, 150);
        for (int b = 0; b < 8; b++) {
            double t0 = b * 4;
            for (int m : chords[b]) pad.choir(t0, 4, m + 12, 0.5);
            int[] pat = {0, 0, 0, 12, 0, 0, 7, 12};
            for (int i = 0; i < 8; i++) bass.note(t0 + i * 0.5, 0.4, roots[b] + pat[i], SAW, 0.9, 0.003, 0.05, 650, 0, 0);
            // batería: doble bombo, caja en 2 y 4, platillo al inicio de cada 4 compases
            for (double k : new double[]{0, 0.5, 2, 2.5, 3.25, 3.5}) drums.kick(t0 + k, k == 0 || k == 2 ? 1.0 : 0.75);
            drums.snare(t0 + 1, 0.9); drums.snare(t0 + 3, 0.9);
            if (b % 4 == 0) drums.crash(t0, 0.5);
            if (b % 4 == 3) { for (double q : new double[]{2.5, 2.75, 3, 3.25, 3.5, 3.75}) drums.snare(t0 + q, 0.5); drums.tom(t0 + 3.5, 52, 0.7); drums.tom(t0 + 3.75, 47, 0.7); }
            // percusión de doble tiempo (capa de ritmo)
            for (int i = 0; i < 16; i++) perc.hat(t0 + i * 0.25, i % 4 == 2 ? 0.7 : (i % 2 == 1 ? 0.45 : 0.3), false);
            perc.tom(t0 + 1.75, 57, 0.4); perc.tom(t0 + 3.25, 55, 0.4);
        }
        double[][] mel = {
                {0, .5, 76}, {.5, .5, 76}, {1, 1, 79}, {2, 1, 83}, {3, 1, 81},
                {4, .5, 79}, {4.5, .5, 79}, {5, 1, 76}, {6, 2, 72},
                {8, 1, 81}, {9, 1, 84}, {10, 1, 81}, {11, 1, 76},
                {12, 1, 78}, {13, 1, 81}, {14, 1, 83}, {15, 1, 86},
                {16, .5, 76}, {16.5, .5, 83}, {17, 1, 86}, {18, 1, 83}, {19, 1, 79},
                {20, 1, 84}, {21, 1, 79}, {22, 1, 76}, {23, 1, 79},
                {24, 1, 81}, {25, 1, 78}, {26, 1, 74}, {27, 1, 78},
                {28, 1, 83}, {29, 1, 81}, {30, 1, 78}, {31, 1, 75}};
        for (double[] n : mel) lead.note(n[0], n[1] * 0.92, n[2], SAW2, 0.85, 0.01, 0.15, 4200, 6.0, 0.22);
        pad.save("boss_pad.wav", 0.5); bass.save("boss_bass.wav", 0.6); drums.save("boss_drums.wav", 0.65);
        lead.save("boss_lead.wav", 0.5); perc.save("boss_perc.wav", 0.4);
    }
}

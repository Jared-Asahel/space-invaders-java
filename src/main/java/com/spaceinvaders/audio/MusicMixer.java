package com.spaceinvaders.audio;

/**
 * Mezclador de la música adaptativa (DSP puro, sin dispositivo de audio: se puede probar sin sonido). Reproduce todas las capas
 * de cada tema SINCRONIZADAS (un único contador de posición por tema) y modifica su volumen con transiciones suaves:
 * <ul>
 *   <li>Cada capa sube o baja de volumen con un filtro de un polo (constante de tiempo ~0,5 s), sin saltos.</li>
 *   <li>Una capa que debe SUBIR mientras el tema ya suena espera al siguiente compás (cuantización), para que entre «en el tiempo».</li>
 *   <li>Al cambiar de tema (menú → combate → jefe) los volúmenes se cruzan con una transición más larga (~1,1 s); un tema silenciado
 *       vuelve a empezar desde el principio cuando se reactiva.</li>
 * </ul>
 */
public final class MusicMixer {
    public static final int SAMPLE_RATE = 22050;
    private static final double TAU_LAYER = 0.5, TAU_THEME = 1.1, TAU_MASTER = 0.15;

    private final MusicTheme[] themes = MusicTheme.values();
    private final float[][][] stems;
    private final int[] pos, barLen;
    private final float[][] gain, target, pending;
    private final boolean[][] hasPending;
    private final double[][] alpha;
    private float master = 1f, masterGain = 1f;
    private MusicState state = MusicState.SILENT;

    public MusicMixer(float[][][] stems) {
        this.stems = stems;
        int n = themes.length;
        pos = new int[n]; barLen = new int[n];
        gain = new float[n][]; target = new float[n][]; pending = new float[n][]; hasPending = new boolean[n][]; alpha = new double[n][];
        for (MusicTheme t : themes) {
            int i = t.ordinal();
            barLen[i] = t.samplesPerBar(SAMPLE_RATE);
            gain[i] = new float[t.layers()]; target[i] = new float[t.layers()]; pending[i] = new float[t.layers()];
            hasPending[i] = new boolean[t.layers()]; alpha[i] = new double[t.layers()];
            java.util.Arrays.fill(alpha[i], coef(TAU_LAYER));
        }
    }

    private static double coef(double tau) { return 1 - Math.exp(-1.0 / (tau * SAMPLE_RATE)); }

    public synchronized MusicState getState() { return state; }
    public synchronized void setMasterGain(float g) { masterGain = Math.max(0, Math.min(1, g)); }

    private boolean audible(int t) {
        for (int s = 0; s < gain[t].length; s++) if (gain[t][s] > 0 || target[t][s] > 0 || hasPending[t][s]) return true;
        return false;
    }

    /** Cambia lo que debe sonar. Las subidas dentro de un tema que ya suena se cuantizan al siguiente compás. */
    public synchronized void setState(MusicState s) {
        if (s.equals(state)) return;
        state = s;
        float[][] nt = MusicDirector.targets(s);
        for (MusicTheme th : themes) {
            int t = th.ordinal();
            boolean wasAudible = audible(t);
            boolean willBe = false;
            for (float v : nt[t]) if (v > 0) willBe = true;
            if (willBe && !wasAudible) pos[t] = 0;                                    // el tema entra desde el principio
            for (int l = 0; l < th.layers(); l++) {
                float newT = nt[t][l];
                double tau = (!willBe || !wasAudible) ? TAU_THEME : TAU_LAYER;        // cruce de temas más lento que el de capas
                alpha[t][l] = coef(tau);
                if (newT > target[t][l] && wasAudible && willBe) { pending[t][l] = newT; hasPending[t][l] = true; }   // sube al próximo compás
                else { target[t][l] = newT; hasPending[t][l] = false; }
            }
        }
    }

    /** Genera {@code frames} muestras mono en {@code out} (de -1 a 1). */
    public synchronized void render(float[] out, int frames) {
        double ma = coef(TAU_MASTER);
        for (int i = 0; i < frames; i++) {
            master += (float) ((masterGain - master) * ma);
            double sum = 0;
            for (MusicTheme th : themes) {
                int t = th.ordinal();
                if (!audible(t)) { pos[t] = 0; continue; }
                int p = pos[t];
                if (p % barLen[t] == 0) {                                             // línea de compás: entran las capas pendientes
                    for (int l = 0; l < th.layers(); l++) if (hasPending[t][l]) { target[t][l] = pending[t][l]; hasPending[t][l] = false; }
                }
                boolean any = false;
                for (int l = 0; l < th.layers(); l++) {
                    float g = gain[t][l];
                    g += (float) ((target[t][l] - g) * alpha[t][l]);
                    if (g < 0.002f && target[t][l] == 0) g = 0;                          // por debajo de -54 dB es inaudible: se corta
                    gain[t][l] = g;
                    if (g > 0) { sum += stems[t][l][p] * g; any = true; }
                }
                if (++pos[t] >= stems[t][0].length) pos[t] = 0;
                if (!any && !hasAnyTarget(t)) pos[t] = 0;
            }
            out[i] = (float) Math.tanh(sum * 0.55 * master);                          // limitador suave: nunca satura
        }
    }

    private boolean hasAnyTarget(int t) { for (float v : target[t]) if (v > 0) return true; for (boolean b : hasPending[t]) if (b) return true; return false; }

    // ---- lectura para pruebas y diagnóstico
    public synchronized float getGain(MusicTheme t, int layer) { return gain[t.ordinal()][layer]; }
    public synchronized float getTarget(MusicTheme t, int layer) { return target[t.ordinal()][layer]; }
    public synchronized boolean isPending(MusicTheme t, int layer) { return hasPending[t.ordinal()][layer]; }
    public synchronized boolean isActive(MusicTheme t) { return audible(t.ordinal()); }
    public synchronized int getPosition(MusicTheme t) { return pos[t.ordinal()]; }
}

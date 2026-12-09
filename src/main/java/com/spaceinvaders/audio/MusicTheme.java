package com.spaceinvaders.audio;

/**
 * Temas de la música adaptativa. Cada tema es un conjunto de CAPAS (stems) con el mismo tempo y la misma longitud de bucle
 * exacta, así que pueden sonar a la vez, sincronizadas, con volúmenes distintos. Los archivos los genera {@code tools/MusicGenerator.java}.
 */
public enum MusicTheme {
    MENU(84, 4, "menu_pad", "menu_arp", "menu_bell"),
    COMBAT(140, 8, "combat_pad", "combat_bass", "combat_drums", "combat_arp", "combat_lead"),
    BOSS(150, 8, "boss_pad", "boss_bass", "boss_drums", "boss_lead", "boss_perc");

    /** Índices de capa del tema MENU. */
    public static final int M_PAD = 0, M_ARP = 1, M_BELL = 2;
    /** Índices de capa del tema COMBAT. */
    public static final int C_PAD = 0, C_BASS = 1, C_DRUMS = 2, C_ARP = 3, C_LEAD = 4;
    /** Índices de capa del tema BOSS. */
    public static final int B_PAD = 0, B_BASS = 1, B_DRUMS = 2, B_LEAD = 3, B_PERC = 4;

    private final int bpm, bars; private final String[] stems;
    MusicTheme(int bpm, int bars, String... stems) { this.bpm = bpm; this.bars = bars; this.stems = stems; }

    public int getBpm() { return bpm; }
    public int getBars() { return bars; }
    public int layers() { return stems.length; }
    public String getStemName(int i) { return stems[i]; }
    public String getStemPath(int i) { return "/sounds/music/" + stems[i] + ".wav"; }
    /** Muestras de un compás (4 pulsos) a la frecuencia de muestreo dada. */
    public int samplesPerBar(int sampleRate) { return (int) Math.round(sampleRate * 60.0 / bpm * 4); }
    /** Longitud exacta del bucle en muestras. */
    public int loopSamples(int sampleRate) { return samplesPerBar(sampleRate) * bars; }
}

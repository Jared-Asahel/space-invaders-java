package com.spaceinvaders.audio;

/**
 * Qué música debe sonar. {@code intensity} (1-5) sube con las oleadas y el sector; {@code bossPhase} (1-3) cambia la instrumentación
 * y el ritmo del tema del jefe; {@code finalBoss} añade la melodía desde la fase 1.
 */
public record MusicState(Scene scene, int intensity, int bossPhase, boolean finalBoss) {
    public enum Scene { SILENT, MENU, LULL, COMBAT, BOSS_BUILDUP, BOSS }

    public static final MusicState SILENT = new MusicState(Scene.SILENT, 0, 0, false);
    public static final MusicState MENU = new MusicState(Scene.MENU, 0, 0, false);
    public static final MusicState LULL = new MusicState(Scene.LULL, 0, 0, false);

    public static MusicState combat(int intensity) { return new MusicState(Scene.COMBAT, Math.max(1, Math.min(5, intensity)), 0, false); }
    public static MusicState buildup(boolean finalBoss) { return new MusicState(Scene.BOSS_BUILDUP, 0, 0, finalBoss); }
    public static MusicState boss(int phase, boolean finalBoss) { return new MusicState(Scene.BOSS, 0, Math.max(1, Math.min(3, phase)), finalBoss); }
}

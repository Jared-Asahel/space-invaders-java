package com.spaceinvaders.audio;

import com.spaceinvaders.entities.Boss;
import com.spaceinvaders.game.GameEngine;

/**
 * Decide la música a partir del estado de juego (lógica pura, sin audio): qué tema suena y con qué volumen objetivo cada capa.
 * <ul>
 *   <li>Menú: tema tranquilo (pad, arpegio y campanas).</li>
 *   <li>Combate: la intensidad (1-5) enciende capas progresivamente — pad+bajo+batería suave → + arpegio → + melodía → todo —
 *       según la oleada y el sector, no solo subiendo el volumen.</li>
 *   <li>Entre oleadas y recuento: el mismo tema de combate reducido a pad y bajo (respiro).</li>
 *   <li>Jefe: tensión (coro y bajo) mientras avisa y entra; fase 1 base rítmica; fase 2 melodía y percusión; fase 3 todo y percusión de doble tiempo.</li>
 * </ul>
 */
public final class MusicDirector {
    private MusicDirector() { }

    private static final float[][] COMBAT = {          // pad, bajo, batería, arpegio, melodía
            {0, 0, 0, 0, 0},
            {0.80f, 0.90f, 0.55f, 0.00f, 0.00f},       // 1: base
            {0.80f, 0.90f, 0.80f, 0.60f, 0.00f},       // 2: + arpegio
            {0.70f, 1.00f, 0.90f, 0.80f, 0.60f},       // 3: + melodía
            {0.70f, 1.00f, 1.00f, 0.90f, 0.85f},       // 4
            {0.65f, 1.00f, 1.00f, 1.00f, 1.00f}};      // 5: máxima
    private static final float[] COMBAT_LULL = {0.80f, 0.55f, 0, 0, 0};
    private static final float[] BOSS_BUILDUP = {1.00f, 0.60f, 0, 0, 0.35f};                // coro, bajo, -, -, percusión leve
    private static final float[][] BOSS = {            // coro, bajo, batería, melodía, percusión
            {0, 0, 0, 0, 0},
            {0.70f, 1.00f, 0.85f, 0.00f, 0.00f},       // fase 1
            {0.70f, 1.00f, 1.00f, 0.90f, 0.60f},       // fase 2: melodía + percusión
            {0.80f, 1.00f, 1.00f, 1.00f, 1.00f}};      // fase 3: percusión de doble tiempo a tope
    private static final float[] MENU = {0.90f, 0.70f, 0.60f};

    /** Volumen objetivo de cada capa de cada tema: {@code [tema.ordinal()][capa]}. */
    public static float[][] targets(MusicState s) {
        float[][] t = new float[MusicTheme.values().length][];
        for (MusicTheme th : MusicTheme.values()) t[th.ordinal()] = new float[th.layers()];
        switch (s.scene()) {
            case SILENT -> { }
            case MENU -> t[MusicTheme.MENU.ordinal()] = MENU.clone();
            case LULL -> t[MusicTheme.COMBAT.ordinal()] = COMBAT_LULL.clone();
            case COMBAT -> t[MusicTheme.COMBAT.ordinal()] = COMBAT[Math.max(1, Math.min(5, s.intensity()))].clone();
            case BOSS_BUILDUP -> t[MusicTheme.BOSS.ordinal()] = BOSS_BUILDUP.clone();
            case BOSS -> {
                float[] b = BOSS[Math.max(1, Math.min(3, s.bossPhase()))].clone();
                if (s.finalBoss()) {                       // el jefe final es más épico: melodía desde la fase 1 y coro más presente
                    b[MusicTheme.B_LEAD] = Math.max(b[MusicTheme.B_LEAD], 0.55f);
                    b[MusicTheme.B_PAD] = Math.min(1f, b[MusicTheme.B_PAD] + 0.2f);
                }
                t[MusicTheme.BOSS.ordinal()] = b;
            }
        }
        return t;
    }

    /** Intensidad de combate: la oleada actual (1-5) + 1 por cada dos sectores superados (máx. 5). */
    public static int intensityFor(int wave, int sector) { return Math.max(1, Math.min(5, wave + Math.max(0, sector - 1) / 2)); }

    /** Estado musical correspondiente al estado del motor. */
    public static MusicState stateFor(GameEngine e) {
        boolean fin = e.getBoss() != null ? e.getBoss().getType().isFinal() : com.spaceinvaders.managers.LevelManager.isFinalSector(e.getSector());
        return switch (e.getPhase()) {
            case READY, PLAYING -> MusicState.combat(intensityFor(e.getWave(), e.getSector()));
            case LEVEL_CLEAR, UPGRADE_CHOICE, BOSS_DEFEAT -> MusicState.LULL;
            case BOSS_WARNING, BOSS_INTRO -> MusicState.buildup(fin);
            case BOSS_FIGHT -> { Boss b = e.getBoss(); yield MusicState.boss(b == null ? 1 : b.getPhase(), fin); }
            case SECTOR_CLEAR -> e.isCampaignComplete() ? MusicState.MENU : MusicState.LULL;
            case DYING, GAME_OVER -> MusicState.SILENT;
        };
    }
}

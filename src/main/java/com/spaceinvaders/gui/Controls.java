package com.spaceinvaders.gui;

/** Teclas de cada jugador (única fuente de verdad para el panel de juego, el HUD y las instrucciones). */
final class Controls {
    private Controls() { }

    enum Ability { CHARGE, BOMB, DASH }

    /** Teclas de habilidad según modo: 1 jugador (Z X C), J1 (Q E R) y J2 (↑ ENTER ↓). */
    static String key(int playerCount, int playerIndex, Ability a) {
        if (playerCount == 1) return switch (a) { case CHARGE -> "Z"; case BOMB -> "X"; case DASH -> "C"; };
        if (playerIndex == 0) return switch (a) { case CHARGE -> "Q"; case BOMB -> "E"; case DASH -> "R"; };
        return switch (a) { case CHARGE -> "↑"; case BOMB -> "⏎"; case DASH -> "↓"; };
    }

    /** Descripción larga de las teclas de habilidad (para pistas y pantalla de instrucciones). */
    static String describe(int playerCount, int playerIndex) {
        return "CARGADO " + key(playerCount, playerIndex, Ability.CHARGE) + " (MANTENER)  ·  BOMBA " + key(playerCount, playerIndex, Ability.BOMB)
                + "  ·  ESQUIVA " + key(playerCount, playerIndex, Ability.DASH);
    }
}

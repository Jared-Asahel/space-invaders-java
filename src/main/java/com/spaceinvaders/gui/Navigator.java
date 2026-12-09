package com.spaceinvaders.gui;

import com.spaceinvaders.game.GameResult;

/** Contrato de navegación entre pantallas: los paneles lo usan sin conocer a {@link MainFrame}. */
public interface Navigator {
    enum Screen { MENU, MODE_SELECT, GAME, PAUSE, INSTRUCTIONS, SCORES, OPTIONS, GAME_OVER }

    void showMenu();
    /** Navega directamente a una pantalla (p. ej. volver a Pausa desde Opciones). */
    void goTo(Screen screen);
    /** Pantalla previa a la partida: elegir 1 jugador o cooperativo y ver los controles. */
    void showModeSelect();
    /** Inicia una partida nueva de 1 ó 2 jugadores. */
    void startGame(int players);
    /** Reinicia la partida con el mismo modo que la anterior. */
    void restartGame();
    void pauseGame();
    void resumeGame();
    void showInstructions();
    void showScores();
    void showOptions(Screen backTarget);
    void showGameOver(GameResult result);
    void showError(String title, String message);
    /** Pide confirmación al usuario (diálogo con la estética del juego). */
    boolean confirm(String title, String message);
    void exit();
}

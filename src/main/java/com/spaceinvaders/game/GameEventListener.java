package com.spaceinvaders.game;

/** Canal de comunicación Lógica → GUI/Audio. El motor no conoce Swing ni javax.sound. */
public interface GameEventListener {
    void onEvent(GameEvent event);
    void onGameOver(GameResult result);
    /** Evaluación de un sector terminado (para guardar rangos y medallas); opcional. */
    default void onSectorEvaluated(SectorEvaluation evaluation, boolean campaignComplete) { }
}

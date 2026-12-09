package com.spaceinvaders.game;

/** Estado de las teclas de juego; la GUI lo actualiza y el motor lo consulta en cada paso. */
public class InputState {
    public boolean left, right, fire;
    /** Habilidades: disparo cargado (se mantiene pulsada), bomba y esquiva (el motor detecta la pulsación). */
    public boolean charge, bomb, dash;
    public int direction() { return (right ? 1 : 0) - (left ? 1 : 0); }
    public void reset() { left = right = fire = charge = bomb = dash = false; }
}

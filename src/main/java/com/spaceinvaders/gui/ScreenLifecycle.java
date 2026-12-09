package com.spaceinvaders.gui;

/** Ciclo de vida de una pantalla: se avisa cuando se muestra u oculta (para iniciar/detener animaciones). */
public interface ScreenLifecycle {
    void onShow();
    void onHide();
}

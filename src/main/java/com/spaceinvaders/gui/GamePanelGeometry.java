package com.spaceinvaders.gui;

import java.awt.Rectangle;

/** Zonas clicables del HUD (compartidas por el renderizador y el MouseListener del panel de juego). */
final class GamePanelGeometry {
    private GamePanelGeometry() { }
    static final Rectangle PAUSE = new Rectangle(750, 13, 30, 30);
    /** Botón «CONTINUAR» de la pantalla de victoria de sector. */
    static final Rectangle CONTINUE = new Rectangle(290, 650, 220, 42);
    /** Pantalla de conclusión de campaña: seguir en el modo infinito (izquierda) o terminar y guardar (derecha). */
    static final Rectangle CONTINUE_INFINITE = new Rectangle(160, 650, 230, 42), FINISH = new Rectangle(410, 650, 230, 42);
    /** Las tres tarjetas de mejora entre oleadas. */
    static final Rectangle[] UPGRADE_CARDS = {new Rectangle(50, 236, 220, 270), new Rectangle(290, 236, 220, 270), new Rectangle(530, 236, 220, 270)};
}

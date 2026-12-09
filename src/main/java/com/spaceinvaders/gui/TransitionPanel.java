package com.spaceinvaders.gui;

import javax.swing.*;
import java.awt.*;

/** Contenedor de las pantallas (CardLayout) que superpone un velo oscuro para los fundidos entre pantallas. */
final class TransitionPanel extends JPanel {
    private double fade;       // 0 = transparente, 1 = opaco

    TransitionPanel(LayoutManager layout) { super(layout); setBackground(Theme.BG); }

    /**
     * Distribución de pantallas para pantalla completa: el panel de juego ocupa toda el área (se escala solo) y las
     * pantallas de menú conservan su tamaño de diseño (800x720) centradas, de modo que sus textos y botones no se descuadran.
     */
    static final class StageLayout extends CardLayout {
        @Override public void layoutContainer(Container parent) {
            super.layoutContainer(parent);
            int w = parent.getWidth(), h = parent.getHeight();
            for (Component c : parent.getComponents()) {
                if (!c.isVisible() || c instanceof GamePanel) continue;
                int cw = Math.min(w, 800), ch = Math.min(h, 720);
                c.setBounds((w - cw) / 2, (h - ch) / 2, cw, ch);
            }
        }
    }

    void setFade(double f) { this.fade = Math.max(0, Math.min(1, f)); repaint(); }
    double getFade() { return fade; }

    @Override protected void paintChildren(Graphics g) {
        super.paintChildren(g);
        if (fade > 0) {
            g.setColor(new Color(3, 3, 22, (int) (fade * 255)));
            g.fillRect(0, 0, getWidth(), getHeight());
        }
    }
}

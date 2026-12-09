package com.spaceinvaders.gui;

import javax.swing.*;
import java.awt.*;

/**
 * Base de las pantallas de menú: pinta el fondo espacial animado y delega el resto en
 * {@link #paintScene(Graphics2D, int, int)}. La animación sólo corre mientras la pantalla está visible
 * (se avisa con {@link #onShow()}/{@link #onHide()}) y usa un {@code javax.swing.Timer}, sin bloquear el EDT.
 */
public abstract class BackgroundPanel extends JPanel implements ScreenLifecycle {
    private static final Color MENU_TINT = new Color(0x1B1B6B);
    private final SpaceBackground background = new SpaceBackground(11, 110);
    private final Timer animation;
    protected double time;
    private long last;

    protected BackgroundPanel() {
        setOpaque(true);
        setPreferredSize(new Dimension(800, 720));
        animation = new Timer(33, e -> {
            long now = System.nanoTime();
            double dt = Math.min(0.1, (now - last) / 1e9);
            last = now; time += dt;
            background.update(dt);
            repaint();
        });
    }

    @Override public void onShow() { last = System.nanoTime(); animation.start(); }
    @Override public void onHide() { animation.stop(); }

    @Override protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Theme.hints(g);
        background.paint(g, getWidth(), getHeight(), MENU_TINT);
        paintScene(g, getWidth(), getHeight());
        g.dispose();
    }

    /** Dibujo propio de cada pantalla (títulos, sprites...). Se pinta antes que los componentes hijos. */
    protected void paintScene(Graphics2D g, int w, int h) { }
}

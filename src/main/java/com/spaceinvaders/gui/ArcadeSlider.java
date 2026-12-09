package com.spaceinvaders.gui;

import javax.swing.*;
import javax.swing.plaf.basic.BasicSliderUI;
import java.awt.*;

/** Deslizador de volumen con pista y mando pintados a mano (se ve igual en macOS y Windows). */
public class ArcadeSlider extends JSlider {
    public ArcadeSlider(int value, Color accent) {
        super(0, 100, value);
        setOpaque(false);
        setFocusable(true);
        setPreferredSize(new Dimension(230, 34));
        setUI(new UI(this, accent));
    }

    private static final class UI extends BasicSliderUI {
        private final Color accent;
        UI(JSlider s, Color accent) { super(s); this.accent = accent; }

        @Override protected Dimension getThumbSize() { return new Dimension(20, 24); }
        @Override public void paintFocus(Graphics g) { }
        @Override public void paintTicks(Graphics g) { }
        @Override public void paintLabels(Graphics g) { }

        @Override public void paintTrack(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Theme.hints(g);
            Color c = slider.isEnabled() ? accent : Theme.DIM;
            int y = trackRect.y + trackRect.height / 2 - 4, w = trackRect.width, tx = thumbRect.x + thumbRect.width / 2 - trackRect.x;
            g.setColor(new Color(0x15163F)); g.fillRoundRect(trackRect.x, y, w, 8, 8, 8);
            g.setColor(c); g.fillRoundRect(trackRect.x, y, Math.max(8, tx), 8, 8, 8);
            g.setColor(Theme.alpha(c, 160)); g.setStroke(new BasicStroke(1.5f)); g.drawRoundRect(trackRect.x, y, w, 8, 8, 8);
            g.dispose();
        }

        @Override public void paintThumb(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Theme.hints(g);
            Color c = slider.isEnabled() ? accent : Theme.DIM;
            g.setColor(Theme.alpha(c, 60)); g.fillOval(thumbRect.x - 2, thumbRect.y - 1, thumbRect.width + 4, thumbRect.height + 2);
            g.setColor(new Color(0x0B0B2E)); g.fillOval(thumbRect.x + 1, thumbRect.y + 2, thumbRect.width - 2, thumbRect.height - 4);
            g.setColor(c); g.setStroke(new BasicStroke(2.5f)); g.drawOval(thumbRect.x + 1, thumbRect.y + 2, thumbRect.width - 2, thumbRect.height - 4);
            g.dispose();
        }
    }
}

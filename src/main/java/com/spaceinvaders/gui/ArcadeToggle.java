package com.spaceinvaders.gui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

/** Interruptor ON/OFF con estética arcade (sustituye a JCheckBox para mantener siempre el contraste). */
public class ArcadeToggle extends JToggleButton {
    private double knob;        // 0 = apagado, 1 = encendido (animado)
    private boolean hover;
    private final Timer anim;

    public ArcadeToggle(boolean selected) {
        setSelected(selected);
        knob = selected ? 1 : 0;
        setContentAreaFilled(false); setBorderPainted(false); setFocusPainted(false); setOpaque(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        Dimension d = new Dimension(86, 36);
        setPreferredSize(d); setMinimumSize(d); setMaximumSize(d);
        anim = new Timer(15, e -> {
            double target = isSelected() ? 1 : 0;
            knob += Math.signum(target - knob) * 0.18;
            if (Math.abs(target - knob) < 0.19) { knob = target; ((Timer) e.getSource()).stop(); }
            repaint();
        });
        addItemListener(e -> anim.start());
        addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
            @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
        });
    }

    @Override public void setSelected(boolean b) {
        super.setSelected(b);
        if (anim != null && !anim.isRunning()) knob = b ? 1 : 0;
    }

    @Override protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Theme.hints(g);
        boolean on = isSelected(), enabled = isEnabled();
        Color c = !enabled ? Theme.DIM : on ? Theme.GREEN : new Color(0x7B84B8);
        int w = getWidth() - 4, h = getHeight() - 6;
        g.translate(2, 3);
        g.setColor(Theme.alpha(c, hover ? 70 : 40)); g.fillRoundRect(0, 0, w, h, h, h);
        g.setColor(c); g.setStroke(new BasicStroke(2f)); g.drawRoundRect(0, 0, w, h, h, h);
        int kx = (int) (3 + knob * (w - h));
        g.setColor(c); g.fillOval(kx, 3, h - 6, h - 6);
        g.setFont(Theme.font(11f));
        String t = on ? "ON" : "OFF";
        int tx = on ? 12 : w - 12 - g.getFontMetrics().stringWidth(t);
        g.setColor(on ? Theme.TEXT : Theme.DIM);
        g.drawString(t, tx, h / 2 + 4);
        if (isFocusOwner()) { g.setColor(Theme.alpha(Color.WHITE, 140)); g.setStroke(new BasicStroke(1f, 0, 0, 10f, new float[]{3f, 3f}, 0f)); g.drawRoundRect(-3, -3, w + 6, h + 6, h + 4, h + 4); }
        g.dispose();
    }
}

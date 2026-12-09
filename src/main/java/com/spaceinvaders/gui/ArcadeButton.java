package com.spaceinvaders.gui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.*;

/**
 * Botón con estética arcade: fondo translúcido, borde neón y brillo al pasar el ratón.
 * Usa {@link MouseListener} para el efecto hover/pulsado y soporta navegación con teclado (↑ ↓ y Enter).
 */
public class ArcadeButton extends JButton {
    private final Color accent;
    private boolean hover, pressed;

    public ArcadeButton(String text, Color accent) {
        super(text);
        this.accent = accent;
        setFont(Theme.font(20f));
        setForeground(Theme.TEXT);
        setContentAreaFilled(false); setBorderPainted(false); setFocusPainted(false); setOpaque(false);
        setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
        setAlignmentX(Component.CENTER_ALIGNMENT);
        Dimension d = new Dimension(340, 48);
        setPreferredSize(d); setMinimumSize(d); setMaximumSize(d);
        addMouseListener(new MouseAdapter() {
            @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
            @Override public void mouseExited(MouseEvent e) { hover = false; pressed = false; repaint(); }
            @Override public void mousePressed(MouseEvent e) { pressed = true; repaint(); }
            @Override public void mouseReleased(MouseEvent e) { pressed = false; repaint(); }
        });
        // Navegación con teclado entre botones
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke("ENTER"), "click");
        getActionMap().put("click", new AbstractAction() { @Override public void actionPerformed(ActionEvent e) { doClick(); } });
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke("DOWN"), "next");
        getActionMap().put("next", new AbstractAction() { @Override public void actionPerformed(ActionEvent e) { transferFocus(); } });
        getInputMap(WHEN_FOCUSED).put(KeyStroke.getKeyStroke("UP"), "prev");
        getActionMap().put("prev", new AbstractAction() { @Override public void actionPerformed(ActionEvent e) { transferFocusBackward(); } });
    }

    public ArcadeButton(String text, Color accent, int width, int height, float fontSize) {
        this(text, accent);
        Dimension d = new Dimension(width, height);
        setPreferredSize(d); setMinimumSize(d); setMaximumSize(d);
        setFont(Theme.font(fontSize));
    }

    @Override protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Theme.hints(g);
        int w = getWidth() - 6, h = getHeight() - 6, off = pressed ? 2 : 0;
        boolean on = isEnabled();
        Color c = on ? accent : Theme.DIM;
        g.translate(3, 3 + off);
        if (hover && on) { g.setColor(Theme.alpha(c, 40)); g.fillRoundRect(-3, -3, w + 6, h + 6, 22, 22); }
        g.setPaint(new GradientPaint(0, 0, Theme.alpha(c, hover ? 120 : 60), 0, h, Theme.alpha(c, hover ? 55 : 18)));
        g.fillRoundRect(0, 0, w, h, 16, 16);
        g.setStroke(new BasicStroke(2f));
        g.setColor(hover && on ? Theme.mix(c, Color.WHITE, 0.4) : c);
        g.drawRoundRect(0, 0, w, h, 16, 16);
        if (isFocusOwner()) {
            g.setColor(Theme.alpha(Color.WHITE, 150));
            g.setStroke(new BasicStroke(1f, BasicStroke.CAP_BUTT, BasicStroke.JOIN_MITER, 10f, new float[]{4f, 4f}, 0f));
            g.drawRoundRect(4, 4, w - 8, h - 8, 12, 12);
        }
        g.setFont(getFont());
        FontMetrics fm = g.getFontMetrics();
        g.setColor(on ? (hover ? Color.WHITE : Theme.TEXT) : Theme.DIM);
        g.drawString(getText(), (w - fm.stringWidth(getText())) / 2, (h + fm.getAscent() - fm.getDescent()) / 2);
        g.dispose();
    }
}

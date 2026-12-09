package com.spaceinvaders.gui;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;

/**
 * Diálogos propios (mensaje, error y confirmación) con la identidad visual del juego: sustituyen a
 * {@code JOptionPane}, cuyos colores y botones dependen del Look and Feel del sistema.
 */
public final class ArcadeDialogs {
    private ArcadeDialogs() { }

    /** Construye el contenido del diálogo (separado para poder revisarlo sin abrir una ventana). */
    public static JPanel buildContent(String title, String message, Color accent, ArcadeButton... buttons) {
        JPanel p = new JPanel(new BorderLayout(0, 14)) {
            @Override protected void paintComponent(Graphics g0) {
                Graphics2D g = (Graphics2D) g0.create();
                Theme.hints(g);
                g.setColor(new Color(0x0B0B2E)); g.fillRect(0, 0, getWidth(), getHeight());
                g.setColor(Theme.alpha(accent, 40)); g.fillRect(0, 0, getWidth(), 46);
                g.setColor(accent); g.setStroke(new BasicStroke(3f)); g.drawRect(1, 1, getWidth() - 3, getHeight() - 3);
                g.dispose();
            }
        };
        p.setOpaque(true);
        p.setBorder(BorderFactory.createEmptyBorder(14, 22, 18, 22));
        JLabel t = new JLabel(title);
        t.setFont(Theme.font(18f)); t.setForeground(accent);
        t.setBorder(BorderFactory.createEmptyBorder(0, 0, 8, 0));
        String html = "<html><body style='width:380px'>" + message.replace("&", "&amp;").replace("<", "&lt;").replace("\n", "<br>") + "</body></html>";
        JLabel m = new JLabel(html);
        m.setFont(Theme.font(14f)); m.setForeground(Theme.TEXT);
        JPanel row = new JPanel(new FlowLayout(FlowLayout.CENTER, 12, 0));
        row.setOpaque(false);
        for (ArcadeButton b : buttons) row.add(b);
        p.add(t, BorderLayout.NORTH); p.add(m, BorderLayout.CENTER); p.add(row, BorderLayout.SOUTH);
        return p;
    }

    private static boolean show(Component parent, String title, String message, Color accent, String yes, String no) {
        boolean[] result = {false};
        Window owner = parent == null ? null : SwingUtilities.getWindowAncestor(parent);
        JDialog d = new JDialog(owner, Dialog.ModalityType.APPLICATION_MODAL);
        d.setUndecorated(true);
        ArcadeButton ok = new ArcadeButton(yes, accent, 150, 40, 15f);
        ok.addActionListener(e -> { result[0] = true; d.dispose(); });
        ArcadeButton[] bs = no == null ? new ArcadeButton[]{ok} : new ArcadeButton[]{ok, noButton(d, no)};
        JPanel content = buildContent(title, message, accent, bs);
        content.getInputMap(JComponent.WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke("ESCAPE"), "close");
        content.getActionMap().put("close", new AbstractAction() { @Override public void actionPerformed(ActionEvent e) { d.dispose(); } });
        d.setContentPane(content);
        d.pack();
        d.setLocationRelativeTo(owner);
        d.getRootPane().setDefaultButton(null);
        d.setVisible(true);
        return result[0];
    }

    private static ArcadeButton noButton(JDialog d, String text) {
        ArcadeButton b = new ArcadeButton(text, Theme.RED, 150, 40, 15f);
        b.addActionListener(e -> d.dispose());
        return b;
    }

    public static void error(Component parent, String title, String message) { show(parent, title, message, Theme.RED, "ACEPTAR", null); }
    public static void info(Component parent, String title, String message) { show(parent, title, message, Theme.CYAN, "ACEPTAR", null); }
    public static boolean confirm(Component parent, String title, String message) { return show(parent, title, message, Theme.YELLOW, "SÍ", "NO"); }
}

package com.spaceinvaders.gui;

import com.spaceinvaders.managers.AppContext;

import javax.swing.*;
import java.awt.*;
import java.awt.event.ActionEvent;
import java.awt.image.BufferedImage;

/**
 * Pantalla de pausa: última imagen del juego oscurecida, título que respira y recordatorio de controles del
 * modo en curso. Ofrece continuar, reiniciar, opciones o salir al menú. Esc o P también reanudan.
 */
public class PausePanel extends MenuScreen {
    private BufferedImage snapshot;
    private int players = 1;
    private final ArcadeButton resume;

    public PausePanel(AppContext ctx, Navigator nav) {
        super(ctx, nav);
        setLayout(new BorderLayout());
        JPanel col = new JPanel();
        col.setOpaque(false);
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        col.setBorder(BorderFactory.createEmptyBorder(268, 0, 0, 0));
        resume = bigButton("CONTINUAR", Theme.GREEN, nav::resumeGame);
        col.add(resume); col.add(Box.createVerticalStrut(10));
        col.add(bigButton("REINICIAR PARTIDA", Theme.CYAN, nav::restartGame)); col.add(Box.createVerticalStrut(10));
        col.add(bigButton("OPCIONES", Theme.PINK, () -> nav.showOptions(Navigator.Screen.PAUSE))); col.add(Box.createVerticalStrut(10));
        col.add(bigButton("MENÚ PRINCIPAL", Theme.RED, nav::showMenu));
        add(col, BorderLayout.CENTER);
        for (String k : new String[]{"P", "ESCAPE"}) getInputMap(WHEN_IN_FOCUSED_WINDOW).put(KeyStroke.getKeyStroke(k), "resume");
        getActionMap().put("resume", new AbstractAction() { @Override public void actionPerformed(ActionEvent e) { nav.resumeGame(); } });
    }

    public void setSnapshot(BufferedImage img) { this.snapshot = img; }
    public void setMode(int players) { this.players = players; }

    @Override public void onShow() { super.onShow(); resume.requestFocusInWindow(); }

    @Override protected void paintComponent(Graphics g0) {
        Graphics2D g = (Graphics2D) g0.create();
        Theme.hints(g);
        int w = getWidth(), h = getHeight();
        if (snapshot != null) g.drawImage(snapshot, 0, 0, w, h, null);
        else { g.setColor(Theme.BG); g.fillRect(0, 0, w, h); }
        g.setPaint(new RadialGradientPaint(w / 2f, h / 2f, h * 0.75f, new float[]{0f, 1f}, new Color[]{new Color(3, 3, 24, 215), new Color(2, 2, 14, 245)}));
        g.fillRect(0, 0, w, h);
        g.setColor(Theme.alpha(new Color(0x07072A), 215));                     // panel que aísla el menú del fondo
        g.fillRoundRect(w / 2 - 210, 112, 420, 440, 28, 28);
        g.setColor(Theme.alpha(Theme.CYAN, 120)); g.setStroke(new BasicStroke(2f));
        g.drawRoundRect(w / 2 - 210, 112, 420, 440, 28, 28);
        double pulse = 0.5 + 0.5 * Math.sin(time * 3);
        Theme.glowText(g, "PAUSA", w / 2, 178, Theme.font(66f), Theme.mix(Theme.CYAN, Color.WHITE, pulse * 0.4));
        Theme.textCenter(g, players == 1 ? "UN JUGADOR" : "COOPERATIVO · DOS JUGADORES", w / 2, 214, Theme.font(15f), Theme.DIM);
        if (((int) (time * 1.6)) % 2 == 0) Theme.textCenter(g, "ESC / P PARA CONTINUAR", w / 2, 240, Theme.font(13f), Theme.YELLOW);
        if (players == 1) {
            Theme.textCenter(g, "← → MOVER · ESPACIO DISPARAR", w / 2, 516, Theme.font(12f), Theme.DIM);
            Theme.textCenter(g, "Z CARGADO · X BOMBA · C ESQUIVA", w / 2, 536, Theme.font(12f), Theme.DIM);
        } else {
            Theme.textCenter(g, "J1: A D · F · Q E R", w / 2 - 110, 524, Theme.font(12f), Theme.P1);
            Theme.textCenter(g, "J2: ← → · ESPACIO · ↑ ⏎ ↓", w / 2 + 110, 524, Theme.font(12f), Theme.P2);
        }
        g.dispose();
    }
}

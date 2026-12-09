package com.spaceinvaders.gui;

import com.spaceinvaders.managers.AppContext;

import javax.swing.*;
import java.awt.*;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;

/**
 * Selección de modo previa a la partida: «1 JUGADOR» o «2 JUGADORES (cooperativo local)». Cada tarjeta muestra
 * los controles del modo antes de empezar y se puede activar con su botón o haciendo clic en la tarjeta.
 */
public class ModeSelectPanel extends MenuScreen {
    private final ArcadeButton back;
    private final ModeCard solo, coop;

    public ModeSelectPanel(AppContext ctx, Navigator nav) {
        super(ctx, nav);
        setLayout(new BorderLayout());
        solo = new ModeCard(1);
        coop = new ModeCard(2);
        JPanel cards = new JPanel(new GridLayout(1, 2, 24, 0));
        cards.setOpaque(false);
        cards.add(solo); cards.add(coop);
        JPanel holder = new JPanel(new BorderLayout());
        holder.setOpaque(false);
        holder.setBorder(BorderFactory.createEmptyBorder(112, 40, 6, 40));
        holder.add(cards, BorderLayout.CENTER);
        add(holder, BorderLayout.CENTER);
        JPanel south = new JPanel(new FlowLayout(FlowLayout.CENTER));
        south.setOpaque(false);
        south.setBorder(BorderFactory.createEmptyBorder(6, 0, 24, 0));
        back = smallButton("VOLVER", Theme.CYAN, 220, nav::showMenu);
        south.add(back);
        add(south, BorderLayout.SOUTH);
    }

    @Override public void onShow() { super.onShow(); solo.start.requestFocusInWindow(); }

    @Override protected void paintScene(Graphics2D g, int w, int h) {
        Theme.glowText(g, "ELIGE TU MODO", w / 2, 70, Theme.font(40f), Theme.GREEN);
        Theme.textCenter(g, "LOS CONTROLES DE CADA MODO SE MUESTRAN EN LA TARJETA", w / 2, 98, Theme.font(12f), Theme.DIM);
    }

    /** Tarjeta de un modo: dibuja sprites y controles; contiene el botón de inicio. */
    private final class ModeCard extends JPanel {
        private final int players;
        private final Color accent;
        private final ArcadeButton start;
        private boolean hover;

        ModeCard(int players) {
            this.players = players;
            this.accent = players == 1 ? Theme.CYAN : Theme.PINK;
            setOpaque(false);
            setLayout(new BorderLayout());
            start = bigButton(players == 1 ? "1 JUGADOR" : "2 JUGADORES", players == 1 ? Theme.GREEN : Theme.PINK, () -> nav.startGame(players));
            start.setPreferredSize(new Dimension(280, 48));
            start.setMaximumSize(new Dimension(280, 48));
            JPanel south = new JPanel(new FlowLayout(FlowLayout.CENTER, 0, 0));
            south.setOpaque(false);
            south.setBorder(BorderFactory.createEmptyBorder(0, 0, 20, 0));
            south.add(start);
            add(south, BorderLayout.SOUTH);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            addMouseListener(new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { hover = true; repaint(); }
                @Override public void mouseExited(MouseEvent e) { hover = false; repaint(); }
                @Override public void mouseClicked(MouseEvent e) { start.doClick(); }
            });
        }

        @Override protected void paintComponent(Graphics g0) {
            Graphics2D g = (Graphics2D) g0.create();
            Theme.hints(g);
            int w = getWidth(), h = getHeight();
            g.setColor(Theme.alpha(new Color(0x080826), hover ? 235 : 205));
            g.fillRoundRect(0, 0, w - 1, h - 1, 24, 24);
            g.setColor(Theme.alpha(accent, hover ? 255 : 170));
            g.setStroke(new BasicStroke(hover ? 3.5f : 2.5f));
            g.drawRoundRect(1, 1, w - 3, h - 3, 24, 24);
            Theme.glowText(g, players == 1 ? "UN JUGADOR" : "COOPERATIVO", w / 2, 46, Theme.font(24f), accent);
            Theme.textCenter(g, players == 1 ? "SOLO CONTRA LA INVASIÓN" : "DOS JUGADORES · MISMA PANTALLA", w / 2, 70, Theme.font(12f), Theme.DIM);
            int bob = (int) Math.round(Math.sin(time * 2.2) * 3);
            if (players == 1) {
                drawShip2x(g, 0, w / 2 - 45, 84 + bob);
            } else {
                drawShip2x(g, 0, w / 2 - 105, 84 + bob);
                drawShip2x(g, 1, w / 2 + 15, 84 - bob);
            }
            if (players == 1) drawSoloControls(g, w); else drawCoopControls(g, w);
            g.dispose();
        }

        /** Nave ampliada 2x (sin suavizado) con sus motores encendidos. */
        private void drawShip2x(Graphics2D g, int idx, int x, int y) {
            Graphics2D t = (Graphics2D) g.create();
            t.translate(x, y);
            t.scale(2, 2);
            GameRenderer.drawFlame(t, 0, 0, idx, 0.6, time);
            t.drawImage(ctx.resources().getImage("/images/player" + (idx + 1) + ".png"), 0, 0, null);
            t.dispose();
        }

        private void drawSoloControls(Graphics2D g, int w) {
            int y = 196;
            Font lf = Theme.font(12f);
            Theme.text(g, "MOVER", 26, y + 19, lf, Theme.TEXT);
            int x = 130;
            x += Theme.keyCap(g, "←", x, y, Theme.CYAN) + 6; Theme.keyCap(g, "→", x, y, Theme.CYAN);
            Theme.text(g, "o  A / D", 218, y + 19, Theme.font(11f), Theme.DIM);
            y += 44;
            Theme.text(g, "DISPARAR", 26, y + 19, lf, Theme.TEXT);
            Theme.keyCap(g, "ESPACIO", 130, y, Theme.CYAN);
            y += 44;
            Theme.text(g, "PAUSA", 26, y + 19, lf, Theme.TEXT);
            Theme.keyCap(g, "ESC", 130, y, Theme.CYAN);
            String[] notes = {"· 5 OLEADAS + JEFE POR SECTOR", "· SOLO SE GUARDAN LOS RÉCORDS", "· LA PARTIDA EN CURSO NO SE GUARDA"};
            for (int i = 0; i < notes.length; i++) Theme.text(g, notes[i], 26, y + 66 + i * 26, Theme.font(12f), Theme.DIM);
        }

        private void drawCoopControls(Graphics2D g, int w) {
            Font nf = Theme.font(15f), lf = Theme.font(11f);
            int y = 176;
            Theme.text(g, "J1", 22, y + 20, nf, Theme.P1);
            int x = 58; x += Theme.keyCap(g, "A", x, y, Theme.P1) + 5; Theme.keyCap(g, "D", x, y, Theme.P1);
            Theme.text(g, "MOVER", 128, y + 19, lf, Theme.TEXT);
            Theme.keyCap(g, "F", 196, y, Theme.P1); Theme.text(g, "FUEGO", 232, y + 19, lf, Theme.TEXT);
            y += 44;
            Theme.text(g, "J2", 22, y + 20, nf, Theme.P2);
            x = 58; x += Theme.keyCap(g, "←", x, y, Theme.P2) + 5; Theme.keyCap(g, "→", x, y, Theme.P2);
            Theme.text(g, "MOVER", 128, y + 19, lf, Theme.TEXT);
            int cw = Theme.keyCap(g, "ESPACIO", 196, y, Theme.P2); Theme.text(g, "FUEGO", 196 + cw + 6, y + 19, lf, Theme.TEXT);
            y += 44;
            Theme.text(g, "PAUSA", 22, y + 19, lf, Theme.TEXT);
            Theme.keyCap(g, "ESC", 128, y, Theme.CYAN);
            String[] notes = {"· PUNTOS Y OLEADAS COMPARTIDOS", "· VIDAS Y BONUS INDEPENDIENTES", "· UNA VIDA EXTRA REVIVE AL COMPAÑERO"};
            for (int i = 0; i < notes.length; i++) Theme.text(g, notes[i], 22, y + 66 + i * 26, Theme.font(12f), Theme.DIM);
        }
    }
}

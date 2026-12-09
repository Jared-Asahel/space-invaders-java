package com.spaceinvaders.gui;

import com.spaceinvaders.entities.AlienType;
import com.spaceinvaders.managers.AppContext;

import javax.swing.*;
import java.awt.*;

/** Pantalla principal: título, desfile de alienígenas y las dos naves animadas, récord y botones de navegación. */
public class MenuPanel extends MenuScreen {
    private static final AlienType[] PARADE = {AlienType.SQUID, AlienType.CRAB, AlienType.OCTOPUS, AlienType.ARMORED, AlienType.OCTOPUS, AlienType.CRAB};
    private final ArcadeButton play;

    public MenuPanel(AppContext ctx, Navigator nav) {
        super(ctx, nav);
        setLayout(new BorderLayout());
        JPanel col = new JPanel();
        col.setOpaque(false);
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        col.setBorder(BorderFactory.createEmptyBorder(342, 0, 0, 0));
        play = bigButton("JUGAR", Theme.GREEN, nav::showModeSelect);
        col.add(play);
        col.add(Box.createVerticalStrut(10));
        col.add(bigButton("INSTRUCCIONES", Theme.CYAN, nav::showInstructions));
        col.add(Box.createVerticalStrut(10));
        col.add(bigButton("RÉCORDS", Theme.YELLOW, nav::showScores));
        col.add(Box.createVerticalStrut(10));
        col.add(bigButton("OPCIONES", Theme.PINK, () -> nav.showOptions(Navigator.Screen.MENU)));
        col.add(Box.createVerticalStrut(10));
        col.add(bigButton("SALIR", Theme.RED, nav::exit));
        add(col, BorderLayout.CENTER);
    }

    @Override public void onShow() { super.onShow(); play.requestFocusInWindow(); }

    @Override protected void paintScene(Graphics2D g, int w, int h) {
        double pulse = 0.5 + 0.5 * Math.sin(time * 2.2);
        Theme.glowText(g, "SPACE INVADERS", w / 2, 100, Theme.font(54f), Theme.mix(Theme.GREEN, Theme.CYAN, pulse * 0.35));
        Theme.glowText(g, "·  C U 2  ·", w / 2, 146, Theme.font(28f), Theme.PINK);
        // desfile de alienígenas con dos fotogramas de animación
        int frame = ((int) (time * 2)) % 2 + 1;
        double sway = Math.sin(time * 1.3) * 70;
        for (int i = 0; i < PARADE.length; i++) {
            AlienType t = PARADE[i];
            int bob = (int) Math.round(Math.sin(time * 3 + i * 0.7) * 2);
            g.drawImage(ctx.resources().getImage("/images/" + t.getSprite() + "_" + frame + ".png"),
                    (int) (w / 2.0 - PARADE.length * 30 + i * 60 + sway) + (36 - t.getWidth()) / 2, 172 + bob, null);
        }
        // OVNI que cruza la pantalla
        int ux = (int) ((time * 80) % (w + 120)) - 60;
        g.drawImage(ctx.resources().getImage("/images/ufo.png"), ux, 218 + (int) Math.round(Math.sin(time * 6) * 2), null);
        // las dos naves, con motores encendidos
        for (int i = 0; i < 2; i++) {
            int px = w / 2 + (i == 0 ? -98 : 53), py = 252 + (int) Math.round(Math.sin(time * 2 + i * 2) * 3);
            GameRenderer.drawFlame(g, px, py, i, 0.6, time);
            g.drawImage(ctx.resources().getImage("/images/player" + (i + 1) + ".png"), px, py, null);
        }
        int best = ctx.scores().getHighScore();
        String owner = ctx.scores().getHighScoreOwner();
        Theme.textCenter(g, String.format("RÉCORD: %06d%s", best, owner.isEmpty() ? "" : "  (" + owner + ")"), w / 2, 326, Theme.font(15f), Theme.YELLOW);
        int bs = ctx.scores().getBestSector();
        if (bs > 0) Theme.textCenter(g, "MEJOR AVANCE: SECTOR " + bs + " · NIVEL " + ctx.scores().getBestLevel(), w / 2, 344, Theme.font(11f), Theme.CYAN);
        Theme.textCenter(g, "BUAP · FACULTAD DE CIENCIAS DE LA COMPUTACIÓN · PROGRAMACIÓN AVANZADA", w / 2, 674, Theme.font(11f), Theme.DIM);
        String warn = ctx.scores().getStartupWarning();
        if (warn != null) Theme.textCenter(g, "⚠ " + warn, w / 2, 698, Theme.font(11f), new Color(0xFF9A3C));
        else if (!ctx.sound().isAudioAvailable()) Theme.textCenter(g, "Audio no disponible: el juego continúa sin sonido.", w / 2, 698, Theme.font(11f), Theme.DIM);
    }
}

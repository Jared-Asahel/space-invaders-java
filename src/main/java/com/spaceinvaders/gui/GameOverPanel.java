package com.spaceinvaders.gui;

import com.spaceinvaders.exceptions.InvalidPlayerNameException;
import com.spaceinvaders.exceptions.ScorePersistenceException;
import com.spaceinvaders.game.GameResult;
import com.spaceinvaders.managers.AppContext;

import javax.swing.*;
import java.awt.*;

/**
 * Pantalla GAME OVER: muestra puntuación, nivel y récord; permite escribir el nombre para guardar la puntuación
 * y ofrece VOLVER A JUGAR o MENÚ PRINCIPAL. Aquí se ve la integración GUI ↔ excepciones ↔ persistencia.
 */
public class GameOverPanel extends MenuScreen {
    private final JTextField name = new JTextField(12);
    private final JLabel prompt = new JLabel("NOMBRE DEL JUGADOR:");
    private final JLabel message = new JLabel(" ", SwingConstants.CENTER);
    private final ArcadeButton saveButton;
    private GameResult result = new GameResult(0, 1, false);
    private boolean saved;

    public GameOverPanel(AppContext ctx, Navigator nav) {
        super(ctx, nav);
        setLayout(new BorderLayout());
        name.setFont(Theme.font(18f));
        name.setHorizontalAlignment(SwingConstants.CENTER);
        name.setBackground(Theme.PANEL); name.setForeground(Theme.TEXT); name.setCaretColor(Theme.GREEN);
        name.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.CYAN, 2), BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        name.setMaximumSize(new Dimension(240, 40));
        name.addActionListener(e -> saveScore());                // Enter en el campo guarda
        message.setFont(Theme.font(13f));
        message.setAlignmentX(Component.CENTER_ALIGNMENT);
        Dimension msgSize = new Dimension(620, 20);          // tamaño fijo: el texto cambia pero el diseño no
        message.setPreferredSize(msgSize); message.setMaximumSize(msgSize);

        prompt.setFont(Theme.font(14f)); prompt.setForeground(Theme.DIM); prompt.setAlignmentX(Component.CENTER_ALIGNMENT);
        name.setAlignmentX(Component.CENTER_ALIGNMENT);
        saveButton = smallButton("GUARDAR PUNTUACIÓN", Theme.YELLOW, 300, this::saveScore);
        saveButton.setAlignmentX(Component.CENTER_ALIGNMENT);

        JPanel col = new JPanel();
        col.setOpaque(false);
        col.setLayout(new BoxLayout(col, BoxLayout.Y_AXIS));
        col.setBorder(BorderFactory.createEmptyBorder(356, 0, 0, 0));
        col.add(prompt); col.add(Box.createVerticalStrut(6));
        col.add(name); col.add(Box.createVerticalStrut(8));
        col.add(saveButton); col.add(Box.createVerticalStrut(6));
        col.add(message); col.add(Box.createVerticalStrut(14));
        col.add(button("VOLVER A JUGAR", Theme.GREEN, () -> leave(nav::restartGame))); col.add(Box.createVerticalStrut(12));
        col.add(button("MENÚ PRINCIPAL", Theme.CYAN, () -> leave(nav::showMenu)));
        add(col, BorderLayout.CENTER);
    }

    /** Recibe el resultado de la partida, actualiza el récord histórico en disco y prepara el formulario. */
    public void showResult(GameResult r) {
        this.result = r;
        this.saved = false;
        prompt.setText(r.players() == 2 ? "NOMBRE DEL EQUIPO:" : "NOMBRE DEL JUGADOR:");
        name.setText(ctx.scores().getPlayerName());
        boolean any = r.score() > 0;
        name.setEnabled(any); saveButton.setEnabled(any);
        setMessage(any ? " " : "PUNTUACIÓN 0: NO HAY NADA QUE GUARDAR", Theme.DIM);
        try {
            ctx.scores().recordGameEnd(r.score(), r.level(), r.sector());
        } catch (ScorePersistenceException e) {
            setMessage("No se pudo guardar el récord: " + e.getMessage(), new Color(0xFF9A3C));
        }
    }

    private void setMessage(String text, Color c) { message.setText(text); message.setForeground(c); }

    private void saveScore() {
        if (saved || result.score() <= 0) return;
        try {
            ctx.scores().submitScore(name.getText(), result.score(), result.level(), result.players(), result.sector(), result.campaignComplete());
            saved = true;
            saveButton.setEnabled(false); name.setEnabled(false);
            setMessage("PUNTUACIÓN GUARDADA EN LA TABLA DE RÉCORDS", Theme.GREEN);
        } catch (InvalidPlayerNameException e) {
            setMessage(e.getMessage(), Theme.RED);
            name.requestFocusInWindow();
        } catch (ScorePersistenceException e) {
            setMessage("No se pudo escribir el archivo de récords.", Theme.RED);
            nav.showError("Error al guardar", e.getMessage());
        }
    }

    /** Antes de salir intenta guardar; si el nombre es inválido pregunta si se desea salir sin guardar. */
    private void leave(Runnable next) {
        if (!saved && result.score() > 0) {
            saveScore();
            if (!saved) {
                if (!nav.confirm("Puntuación sin guardar", message.getText() + "\n¿Salir sin guardar la puntuación?")) return;
            }
        }
        next.run();
    }

    @Override public void onShow() { super.onShow(); if (name.isEnabled()) { name.requestFocusInWindow(); name.selectAll(); } }

    @Override protected void paintScene(Graphics2D g, int w, int h) {
        if (result.campaignComplete()) Theme.glowText(g, "¡CAMPAÑA COMPLETADA!", w / 2, 120, Theme.font(48f), Theme.YELLOW);
        else Theme.glowText(g, "GAME OVER", w / 2, 120, Theme.font(70f), Theme.RED);
        Font big = Theme.font(24f);
        Theme.textCenter(g, String.format("PUNTUACIÓN  %06d", result.score()), w / 2, 186, big, Theme.GREEN);
        Theme.textCenter(g, "SECTOR " + result.sector() + "  ·  NIVEL " + result.level(), w / 2, 220, big, Theme.CYAN);
        Theme.textCenter(g, String.format("RÉCORD  %06d", Math.max(ctx.scores().getHighScore(), result.score())), w / 2, 254, big, Theme.YELLOW);
        if (result.players() == 2) {
            Theme.textCenter(g, String.format("J1  %06d", result.playerScores()[0]), w / 2 - 105, 284, Theme.font(14f), Theme.P1);
            Theme.textCenter(g, String.format("J2  %06d", result.playerScores()[1]), w / 2 + 105, 284, Theme.font(14f), Theme.P2);
        }
        if (result.newRecord() && ((int) (time * 2.5)) % 2 == 0) Theme.glowText(g, "¡NUEVO RÉCORD!", w / 2, 326, Theme.font(28f), Theme.PINK);
    }
}

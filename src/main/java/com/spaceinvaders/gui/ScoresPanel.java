package com.spaceinvaders.gui;

import com.spaceinvaders.exceptions.ScorePersistenceException;
import com.spaceinvaders.managers.AppContext;
import com.spaceinvaders.persistence.ScoreEntry;

import javax.swing.*;
import javax.swing.table.*;
import java.awt.*;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Tabla de mejores puntuaciones (JTable) leída del {@code ScoreManager}; permite borrar el historial. */
public class ScoresPanel extends MenuScreen {
    private static final DateTimeFormatter FMT = DateTimeFormatter.ofPattern("dd/MM/yyyy HH:mm");
    private final DefaultTableModel model = new DefaultTableModel(new String[]{"#", "JUGADOR", "MODO", "PUNTOS", "SECTOR", "NIVEL", "FECHA"}, 0) {
        @Override public boolean isCellEditable(int r, int c) { return false; }
    };
    private final JScrollPane scroll;
    private final ArcadeButton back;

    public ScoresPanel(AppContext ctx, Navigator nav) {
        super(ctx, nav);
        setLayout(new BorderLayout());
        JTable table = new JTable(model);
        table.setRowHeight(34);
        table.setShowGrid(false);
        table.setFillsViewportHeight(true);
        table.setBackground(Theme.PANEL);
        table.setFocusable(false);
        table.setRowSelectionAllowed(false);
        table.setFont(Theme.font(16f));
        DefaultTableCellRenderer cell = new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean sel, boolean foc, int row, int col) {
                super.getTableCellRendererComponent(t, v, false, false, row, col);
                setHorizontalAlignment(CENTER);
                setBackground(row % 2 == 0 ? Theme.PANEL : new Color(0x101040));
                setForeground(row == 0 ? Theme.YELLOW : row == 1 ? new Color(0xC0C7E0) : row == 2 ? new Color(0xE0A070) : Theme.TEXT);
                return this;
            }
        };
        for (int i = 0; i < table.getColumnCount(); i++) table.getColumnModel().getColumn(i).setCellRenderer(cell);
        table.getColumnModel().getColumn(0).setMaxWidth(50);
        table.getColumnModel().getColumn(2).setMaxWidth(70);
        table.getColumnModel().getColumn(3).setPreferredWidth(110);
        table.getColumnModel().getColumn(4).setMaxWidth(80);
        table.getColumnModel().getColumn(5).setMaxWidth(70);
        table.getColumnModel().getColumn(6).setPreferredWidth(160);
        DefaultTableCellRenderer head = new DefaultTableCellRenderer() {
            @Override public Component getTableCellRendererComponent(JTable t, Object v, boolean s, boolean f, int r, int c) {
                super.getTableCellRendererComponent(t, v, false, false, r, c);
                setHorizontalAlignment(CENTER); setFont(Theme.font(14f));
                setBackground(new Color(0x1E2A6B)); setForeground(Theme.CYAN);
                setBorder(BorderFactory.createMatteBorder(0, 0, 2, 0, Theme.CYAN));
                return this;
            }
        };
        table.getTableHeader().setDefaultRenderer(head);
        table.getTableHeader().setReorderingAllowed(false);
        scroll = new JScrollPane(table);
        scroll.setColumnHeaderView(table.getTableHeader());       // encabezado explícito (no depende de addNotify)
        scroll.setBorder(BorderFactory.createLineBorder(Theme.alpha(Theme.CYAN, 140), 2));
        scroll.getViewport().setBackground(Theme.PANEL);
        JPanel center = new JPanel(new BorderLayout());
        center.setOpaque(false);
        center.setBorder(BorderFactory.createEmptyBorder(150, 60, 10, 60));
        scroll.setPreferredSize(new Dimension(680, 398));
        center.add(scroll, BorderLayout.NORTH);
        add(center, BorderLayout.CENTER);

        JPanel south = new JPanel(new FlowLayout(FlowLayout.CENTER, 20, 0));
        south.setOpaque(false);
        south.setBorder(BorderFactory.createEmptyBorder(0, 0, 28, 0));
        back = smallButton("VOLVER", Theme.CYAN, 200, nav::showMenu);
        south.add(back);
        south.add(smallButton("BORRAR RÉCORDS", Theme.RED, 260, this::clearScores));
        add(south, BorderLayout.SOUTH);
    }

    @Override public void onShow() { refresh(); super.onShow(); back.requestFocusInWindow(); }

    private void refresh() {
        model.setRowCount(0);
        List<ScoreEntry> list = ctx.scores().getTopScores();
        int i = 1;
        for (ScoreEntry e : list) {
            model.addRow(new Object[]{i++, e.getPlayerName(), e.getPlayers() + "P", String.format("%06d", e.getScore()), e.getSector() > 0 ? "S" + e.getSector() + (e.isCompleted() ? "★" : "") : "—", e.getLevel(), e.getDate().format(FMT)});
        }
        scroll.setVisible(!list.isEmpty());
    }

    private void clearScores() {
        if (!nav.confirm("Borrar récords", "¿Borrar todos los récords? Esta acción no se puede deshacer.")) return;
        try {
            ctx.scores().clearScores();
        } catch (ScorePersistenceException e) {
            nav.showError("No se pudo borrar", e.getMessage());
        }
        refresh();
    }

    @Override protected void paintScene(Graphics2D g, int w, int h) {
        Theme.glowText(g, "MEJORES PUNTUACIONES", w / 2, 80, Theme.font(38f), Theme.YELLOW);
        String owner = ctx.scores().getHighScoreOwner();
        Theme.textCenter(g, String.format("RÉCORD HISTÓRICO: %06d%s", ctx.scores().getHighScore(), owner.isEmpty() ? "" : "  ·  " + owner),
                w / 2, 118, Theme.font(16f), Theme.GREEN);
        int bs = ctx.scores().getBestSector();
        Theme.textCenter(g, bs > 0 ? "MEJOR AVANCE DE CAMPAÑA: SECTOR " + bs + " · NIVEL " + ctx.scores().getBestLevel() : "MEJOR AVANCE DE CAMPAÑA: —",
                w / 2, 140, Theme.font(13f), Theme.CYAN);
        StringBuilder rk = new StringBuilder("RANGOS: ");
        java.util.Map<Integer, String> ranks = ctx.scores().getSectorRanks();
        for (int s = 1; s <= com.spaceinvaders.config.GameConfig.CAMPAIGN_SECTORS; s++) rk.append("S").append(s).append(" ").append(ranks.getOrDefault(s, "—")).append("   ");
        java.util.Set<com.spaceinvaders.game.Medal> medals = ctx.scores().getMedals();
        rk.append("·  MEDALLAS ").append(medals.size()).append("/").append(com.spaceinvaders.game.Medal.values().length);
        Theme.textCenter(g, rk.toString(), w / 2, 596, Theme.font(12f), Theme.YELLOW);
        StringBuilder md = new StringBuilder();
        for (com.spaceinvaders.game.Medal m : medals) md.append(m.getLabel()).append("  ");
        Theme.textCenter(g, md.length() == 0 ? "AÚN SIN MEDALLAS: PRECISIÓN, VELOCIDAD, SECTOR INTACTO, OBJETIVOS Y CAMPAÑA" : md.toString(), w / 2, 612, Theme.font(10f), Theme.DIM);
        Theme.textCenter(g, "SOLO SE CONSERVAN LOS RÉCORDS Y EL MEJOR AVANCE · LA PARTIDA EN CURSO NO SE GUARDA", w / 2, 630, Theme.font(11f), Theme.DIM);
        if (model.getRowCount() == 0) {
            Theme.textCenter(g, "AÚN NO HAY RÉCORDS", w / 2, 330, Theme.font(26f), Theme.TEXT);
            Theme.textCenter(g, "¡JUEGA UNA PARTIDA Y SÉ EL PRIMERO!", w / 2, 370, Theme.font(16f), Theme.DIM);
        }
    }
}

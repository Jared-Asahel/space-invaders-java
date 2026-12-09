package com.spaceinvaders.gui;

import com.spaceinvaders.config.GameConfig;
import com.spaceinvaders.entities.Player;
import com.spaceinvaders.entities.UpgradeType;
import com.spaceinvaders.game.*;
import com.spaceinvaders.managers.LevelManager;

import java.awt.*;
import java.util.ArrayList;
import java.util.List;

/** Pantallas completas de la campaña: elección de mejora entre oleadas, victoria de sector con evaluación y conclusión de la campaña. */
final class CampaignScreens {
    private CampaignScreens() { }

    static String commas(int n) { return String.format("%,d", n).replace(',', '.'); }

    static void panel(Graphics2D g, int x, int y, int w, int h, Color edge) {
        g.setColor(Theme.alpha(new Color(0x05051A), 232)); g.fillRoundRect(x, y, w, h, 16, 16);
        g.setColor(Theme.alpha(edge, 210)); g.setStroke(new BasicStroke(2.5f)); g.drawRoundRect(x, y, w, h, 16, 16);
    }

    /** Divide un texto en líneas que caben en {@code maxW} píxeles con la fuente dada. */
    static List<String> wrap(Graphics2D g, String text, Font f, int maxW) {
        FontMetrics fm = g.getFontMetrics(f);
        List<String> lines = new ArrayList<>();
        StringBuilder cur = new StringBuilder();
        for (String word : text.split(" ")) {
            String t = cur.length() == 0 ? word : cur + " " + word;
            if (fm.stringWidth(t) > maxW && cur.length() > 0) { lines.add(cur.toString()); cur = new StringBuilder(word); }
            else cur = new StringBuilder(t);
        }
        if (cur.length() > 0) lines.add(cur.toString());
        return lines;
    }

    static String time(int s) { return String.format("%d:%02d", s / 60, s % 60); }

    // ------------------------------------------------------------------ mejoras entre oleadas
    static void drawUpgrade(Graphics2D g, GameEngine e, int w, double clock) {
        g.setColor(Theme.alpha(new Color(0x03030F), 205)); g.fillRect(0, 0, w, GameConfig.HEIGHT);
        Theme.glowText(g, "ELIGE UNA MEJORA", w / 2, 100, Theme.font(36f), Theme.CYAN);
        boolean beforeBoss = e.getWave() >= GameConfig.WAVES_PER_SECTOR;
        Theme.textCenter(g, "OLEADA " + e.getWave() + " COMPLETADA · " + (beforeBoss ? "SIGUE EL JEFE DEL SECTOR" : "SIGUIENTE: OLEADA " + (e.getWave() + 1) + " DE " + GameConfig.WAVES_PER_SECTOR), w / 2, 132, Theme.font(14f), Theme.TEXT);
        double left = e.getUpgradeTimer();
        g.setColor(new Color(0x15163F)); g.fillRect(w / 2 - 200, 148, 400, 5);
        g.setColor(left < 6 ? Theme.RED : Theme.YELLOW); g.fillRect(w / 2 - 200, 148, (int) (400 * left / 25.0), 5);
        Theme.textCenter(g, String.format("TIEMPO %.0f s (SE CONFIRMA LA TARJETA MARCADA)", Math.ceil(left)), w / 2, 172, Theme.font(10f), Theme.DIM);
        Theme.textCenter(g, "«PRÓXIMA OLEADA» DURA SOLO ESA OLEADA · «TODA LA PARTIDA» SE ACUMULA Y SE CONSERVA", w / 2, 196, Theme.font(10f), Theme.DIM);
        List<UpgradeType> offer = e.getUpgradeOffer();
        for (int i = 0; i < offer.size() && i < GamePanelGeometry.UPGRADE_CARDS.length; i++) card(g, e, offer.get(i), i, GamePanelGeometry.UPGRADE_CARDS[i], clock);
        boolean one = e.getPlayerCount() == 1;
        if (one) Theme.textCenter(g, "← → ELEGIR  ·  ESPACIO / ENTER CONFIRMAR  ·  O PULSA 1 · 2 · 3  ·  O HAZ CLIC EN UNA TARJETA", w / 2, 540, Theme.font(12f), Theme.TEXT);
        else {
            Theme.textCenter(g, "J1: A D ELEGIR · F CONFIRMAR", w / 2 - 180, 540, Theme.font(12f), Theme.P1);
            Theme.textCenter(g, "J2: ← → ELEGIR · ESPACIO CONFIRMAR", w / 2 + 180, 540, Theme.font(12f), Theme.P2);
            Theme.textCenter(g, "CADA PILOTO ELIGE LA SUYA (PUEDEN COINCIDIR) · CLIC / 1-2-3 ELIGEN PARA EL PRIMERO QUE FALTE", w / 2, 562, Theme.font(10f), Theme.DIM);
        }
        int y = 596;
        for (Player p : e.getPlayers()) {
            StringBuilder sb = new StringBuilder(e.getPlayerCount() == 2 ? "J" + (p.getIndex() + 1) + ": " : "TUS MEJORAS: ");
            if (p.getUpgrades().isEmpty()) sb.append("NINGUNA TODAVÍA");
            else for (var en : p.getUpgrades().entrySet()) sb.append(en.getKey().getLabel()).append(" ").append(en.getValue()).append("/").append(en.getKey().getMaxStacks()).append("   ");
            Theme.textCenter(g, sb.toString(), w / 2, y, Theme.font(10f), p.getIndex() == 0 ? Theme.P1 : Theme.P2);
            y += 18;
        }
    }

    private static void card(Graphics2D g, GameEngine e, UpgradeType t, int idx, Rectangle r, double clock) {
        Color c = new Color(t.getRgb());
        g.setColor(Theme.alpha(new Color(0x0A0A25), 240)); g.fillRoundRect(r.x, r.y, r.width, r.height, 14, 14);
        g.setPaint(new GradientPaint(r.x, r.y, Theme.alpha(c, 70), r.x, r.y + 90, Theme.alpha(c, 0)));
        g.fillRoundRect(r.x, r.y, r.width, 90, 14, 14);
        g.setColor(Theme.alpha(c, 170)); g.setStroke(new BasicStroke(2f)); g.drawRoundRect(r.x, r.y, r.width, r.height, 14, 14);
        Theme.text(g, String.valueOf(idx + 1), r.x + 10, r.y + 22, Theme.font(16f), Theme.DIM);
        Theme.textRight(g, t.getScopeLabel(), r.x + r.width - 10, r.y + 20, Theme.font(10f), t.isWaveOnly() ? Theme.YELLOW : Theme.CYAN);
        int cx = r.x + r.width / 2, cy = r.y + 74;
        g.setColor(Theme.alpha(c, 60)); g.fillOval(cx - 30, cy - 30, 60, 60);
        g.setColor(c); g.setStroke(new BasicStroke(3f)); g.drawOval(cx - 30, cy - 30, 60, 60);
        Theme.textCenter(g, t.getLabel().substring(0, 1), cx, cy + 10, Theme.font(30f), Color.WHITE);
        int y = r.y + 134;
        for (String ln : wrap(g, t.getLabel(), Theme.font(14f), r.width - 24)) { Theme.textCenter(g, ln, cx, y, Theme.font(14f), c); y += 18; }
        y += 6;
        for (String ln : wrap(g, t.getDescription(), Theme.font(11f), r.width - 28)) { Theme.textCenter(g, ln, cx, y, Theme.font(11f), Theme.TEXT); y += 15; }
        // nivel actual de cada piloto (solo mejoras de partida)
        if (!t.isWaveOnly()) {
            int yy = r.y + r.height - 26;
            for (Player p : e.getPlayers()) {
                int lv = p.upgradeLevel(t);
                String s = (e.getPlayerCount() == 2 ? "J" + (p.getIndex() + 1) + " " : "") + "NIVEL " + lv + (lv < t.getMaxStacks() ? " → " + (lv + 1) : " (MÁX.)") + " / " + t.getMaxStacks();
                Theme.textCenter(g, s, cx, yy, Theme.font(10f), p.getIndex() == 0 ? Theme.P1 : Theme.P2);
                yy += 13;
            }
        } else Theme.textCenter(g, "SOLO LA PRÓXIMA OLEADA", cx, r.y + r.height - 18, Theme.font(10f), Theme.YELLOW);
        // cursores y confirmaciones
        for (Player p : e.getPlayers()) {
            int i = p.getIndex();
            Color pc = i == 0 ? Theme.P1 : Theme.P2;
            boolean chosen = e.isUpgradeDone(i) && e.getUpgradeChoice(i) == t;
            if (!e.isUpgradeDone(i) && e.getUpgradeCursor(i) == idx) {
                g.setColor(Theme.alpha(pc, 150 + (int) (80 * Math.sin(clock * 8))));
                g.setStroke(new BasicStroke(3.5f)); g.drawRoundRect(r.x - 4 - 4 * i, r.y - 4 - 4 * i, r.width + 8 + 8 * i, r.height + 8 + 8 * i, 16, 16);
                Theme.text(g, (e.getPlayerCount() == 2 ? "J" + (i + 1) : "▶"), r.x + 8 + 24 * i, r.y + r.height + 18 + 12 * i, Theme.font(12f), pc);
            }
            if (chosen) {
                g.setColor(Theme.alpha(pc, 60)); g.fillRoundRect(r.x, r.y, r.width, r.height, 14, 14);
                Theme.text(g, (e.getPlayerCount() == 2 ? "J" + (i + 1) + " " : "") + "✔ ELEGIDA", r.x + 12, r.y + r.height - 44 - 0 * i + 14 * i, Theme.font(12f), pc);
            }
        }
    }

    // ------------------------------------------------------------------ victoria de sector / conclusión de campaña
    static void drawSectorClear(Graphics2D g, GameEngine e, int w, double clock) {
        SectorReport r = e.getSectorReport();
        g.setColor(Theme.alpha(new Color(0x03030F), 205)); g.fillRect(0, 0, w, GameConfig.HEIGHT);
        if (r == null) return;
        boolean fin = r.campaignComplete();
        Color accent = fin ? Theme.YELLOW : Theme.GREEN;
        int x = w / 2 - 330, y = 14, ww = 660, hh = 696;
        panel(g, x, y, ww, hh, fin ? Theme.YELLOW : Theme.GREEN);
        Theme.glowText(g, fin ? "¡CAMPAÑA COMPLETADA!" : "SECTOR " + r.sector() + " COMPLETADO", w / 2, y + 46, Theme.font(fin ? 36f : 32f), accent);
        Theme.textCenter(g, "JEFE DERROTADO: " + r.bossName(), w / 2, y + 74, Theme.font(15f), fin ? Theme.PINK : Theme.YELLOW);
        if (fin) {
            Font f = Theme.font(12f);
            int ey = y + 98;
            for (String ln : wrap(g, "EL LEVIATÁN HA CAÍDO Y LA FLOTA ALIENÍGENA SE RETIRA DE LOS CUATRO SECTORES. LA ESTACIÓN ESTÁ A SALVO... POR AHORA: EL ESPACIO PROFUNDO AÚN GUARDA AMENAZAS.", f, ww - 80)) {
                Theme.textCenter(g, ln, w / 2, ey, f, Theme.TEXT); ey += 17;
            }
        }
        // columna izquierda: puntos
        int ly = y + (fin ? 160 : 118);
        Font f = Theme.font(15f);
        Theme.text(g, "PUNTOS DEL SECTOR", x + 36, ly, f, Theme.TEXT); Theme.textRight(g, commas(r.sectorScore()), x + 330, ly, f, Theme.CYAN);
        Theme.text(g, "BONUS DEL JEFE", x + 36, ly + 28, f, Theme.TEXT); Theme.textRight(g, "+" + commas(r.bossPoints()), x + 330, ly + 28, f, Theme.YELLOW);
        SectorEvaluation ev = r.evaluation();
        if (ev != null) { Theme.text(g, "BONUS DE RANGO " + ev.rank(), x + 36, ly + 56, f, Theme.TEXT); Theme.textRight(g, "+" + commas(ev.rankBonus()), x + 330, ly + 56, f, Theme.PINK); }
        Theme.text(g, "PUNTUACIÓN TOTAL", x + 36, ly + 90, f, Theme.TEXT); Theme.textRight(g, commas(r.totalScore()), x + 330, ly + 90, Theme.font(20f), Theme.GREEN);
        if (ev != null) {
            // columna derecha: rango grande
            int rx = x + 500;
            Color rc = switch (ev.rank()) { case "S" -> Theme.YELLOW; case "A" -> Theme.GREEN; case "B" -> Theme.CYAN; default -> Theme.DIM; };
            g.setColor(Theme.alpha(rc, 40)); g.fillRoundRect(rx - 70, ly - 22, 140, 128, 16, 16);
            g.setColor(Theme.alpha(rc, 200)); g.setStroke(new BasicStroke(3f)); g.drawRoundRect(rx - 70, ly - 22, 140, 128, 16, 16);
            Theme.glowText(g, ev.rank(), rx, ly + 62, Theme.font(78f), rc);
            Theme.textCenter(g, "RANGO", rx, ly - 4, Theme.font(11f), Theme.DIM);
            String prev = r.previousBestRank();
            Theme.textCenter(g, prev == null ? "¡PRIMERA VEZ!" : SectorEvaluation.rankValue(ev.rank()) > SectorEvaluation.rankValue(prev) ? "¡MEJOR QUE " + prev + "!" : "MEJOR: " + prev, rx, ly + 98, Theme.font(10f), Theme.alpha(rc, 230));
            // estadísticas
            int sy = ly + 132;
            Font sf = Theme.font(13f);
            Theme.text(g, "PRECISIÓN", x + 36, sy, sf, Theme.TEXT);
            Theme.textRight(g, ev.accuracyPct() + " %  (" + ev.hits() + "/" + ev.shots() + ")", x + 330, sy, sf, ev.accuracyPct() >= 75 ? Theme.GREEN : Theme.CYAN);
            Theme.text(g, "TIEMPO", x + 36, sy + 24, sf, Theme.TEXT);
            Theme.textRight(g, time(ev.seconds()) + "  (REF. " + time(ev.parSeconds()) + ")", x + 330, sy + 24, sf, ev.seconds() <= ev.parSeconds() ? Theme.GREEN : Theme.YELLOW);
            Theme.text(g, "VIDAS PERDIDAS / QUEDAN", x + 36, sy + 48, sf, Theme.TEXT);
            Theme.textRight(g, ev.livesLost() + " / " + ev.livesLeft(), x + 330, sy + 48, sf, ev.livesLost() == 0 ? Theme.GREEN : Theme.YELLOW);
            Theme.text(g, "OBJETIVOS ALTERNATIVOS", x + 36, sy + 72, sf, Theme.TEXT);
            Theme.textRight(g, ev.objectivesDone() + " / " + ev.objectivesTotal(), x + 330, sy + 72, sf, ev.objectivesDone() == ev.objectivesTotal() ? Theme.GREEN : Theme.YELLOW);
            Theme.text(g, "PUNTUACIÓN DE EVALUACIÓN: " + ev.points() + " / 100  (S ≥ 88 · A ≥ 72 · B ≥ 52)", x + 36, sy + 98, Theme.font(10f), Theme.DIM);
            // medallas
            int my = sy + 126;
            Theme.text(g, "MEDALLAS DEL SECTOR", x + 36, my, Theme.font(13f), Theme.PINK);
            int mx = x + 36;
            if (ev.medals().isEmpty()) Theme.text(g, "NINGUNA ESTA VEZ", mx, my + 26, Theme.font(11f), Theme.DIM);
            for (Medal m : ev.medals()) {
                boolean fresh = r.newMedals().contains(m);
                g.setColor(Theme.alpha(Theme.YELLOW, 60)); g.fillOval(mx, my + 10, 26, 26);
                g.setColor(Theme.YELLOW); g.setStroke(new BasicStroke(2f)); g.drawOval(mx, my + 10, 26, 26);
                Theme.textCenter(g, m.getLabel().substring(0, 1), mx + 13, my + 30, Theme.font(14f), Theme.YELLOW);
                Theme.text(g, m.getLabel() + (fresh ? " ★NUEVA" : ""), mx + 32, my + 28, Theme.font(10f), fresh ? Theme.GREEN : Theme.TEXT);
                mx += 150;
                if (mx > x + ww - 150) { mx = x + 36; my += 30; }
            }
        }
        // recompensas
        int ry = y + hh - 196;
        g.setColor(Theme.alpha(Theme.CYAN, 90)); g.fillRect(x + 36, ry - 22, ww - 72, 2);
        Theme.text(g, "RECOMPENSAS", x + 36, ry, Theme.font(13f), Theme.PINK);
        int yy = ry + 22;
        for (String rw : r.rewards()) {
            Theme.text(g, "▸ " + rw, x + 36, yy, Theme.font(rw.length() > 56 ? 10f : 11f), Theme.TEXT);
            yy += 17;
        }
        if (!fin) Theme.textCenter(g, "SIGUIENTE: SECTOR " + (r.sector() + 1) + " · " + LevelManager.sectorName(r.sector() + 1) + "  (JEFE: " + LevelManager.bossFor(r.sector() + 1).getLabel() + ")", w / 2, y + hh - 66, Theme.font(11f), Theme.DIM);
        else Theme.textCenter(g, "MODO INFINITO: SECTORES 5+ CON LOS JEFES MÁS DUROS · TERMINAR GUARDA LA PARTIDA COMO «CAMPAÑA COMPLETADA»", w / 2, y + hh - 66, Theme.font(10f), Theme.DIM);
        boolean ok = e.canContinue();
        if (fin) {
            button(g, GamePanelGeometry.CONTINUE_INFINITE, "MODO INFINITO", "ENTER / ESPACIO", ok ? Theme.GREEN : Theme.DIM, ok, clock);
            button(g, GamePanelGeometry.FINISH, "TERMINAR Y GUARDAR", "T", ok ? Theme.YELLOW : Theme.DIM, false, clock);
        } else button(g, GamePanelGeometry.CONTINUE, "CONTINUAR", "ENTER / ESPACIO / CLIC", ok ? Theme.GREEN : Theme.DIM, ok, clock);
    }

    private static void button(Graphics2D g, Rectangle b, String label, String hint, Color c, boolean pulse, double clock) {
        g.setColor(Theme.alpha(c, pulse && ((int) (clock * 3)) % 2 == 0 ? 70 : 35)); g.fillRoundRect(b.x, b.y, b.width, b.height, 10, 10);
        g.setColor(c); g.setStroke(new BasicStroke(2.5f)); g.drawRoundRect(b.x, b.y, b.width, b.height, 10, 10);
        Theme.textCenter(g, label, b.x + b.width / 2, b.y + 20, Theme.font(17f), c);
        Theme.textCenter(g, hint, b.x + b.width / 2, b.y + 36, Theme.font(10f), Theme.DIM);
    }
}

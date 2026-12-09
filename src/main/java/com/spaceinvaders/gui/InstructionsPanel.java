package com.spaceinvaders.gui;

import com.spaceinvaders.entities.AlienType;
import com.spaceinvaders.entities.BossType;
import com.spaceinvaders.entities.PowerUpType;
import com.spaceinvaders.managers.AppContext;

import javax.swing.*;
import java.awt.*;
import java.awt.image.BufferedImage;

/** Instrucciones en dos páginas: (1) controles y enemigos; (2) campaña, jefes y poderes. */
public class InstructionsPanel extends MenuScreen {
    private final ArcadeButton back;
    private int page;

    public InstructionsPanel(AppContext ctx, Navigator nav) {
        super(ctx, nav);
        setLayout(new BorderLayout());
        JPanel south = new JPanel(new FlowLayout(FlowLayout.CENTER, 16, 0));
        south.setOpaque(false);
        south.setBorder(BorderFactory.createEmptyBorder(0, 0, 20, 0));
        back = smallButton("VOLVER", Theme.CYAN, 200, nav::showMenu);
        south.add(back);
        south.add(smallButton("CAMBIAR PÁGINA", Theme.YELLOW, 220, this::togglePage));
        add(south, BorderLayout.SOUTH);
    }

    private void togglePage() { page = 1 - page; repaint(); }
    public int getPage() { return page; }

    @Override public void onShow() { page = 0; super.onShow(); back.requestFocusInWindow(); }

    private void row(Graphics2D g, String label, int y, Color c, String... keys) {
        Theme.text(g, label, 48, y + 19, Theme.font(12f), c);
        int x = 200;
        for (String k : keys) {
            if (k.equals("ó")) { Theme.text(g, "ó", x + 2, y + 19, Theme.font(13f), Theme.DIM); x += 24; }   // separador, no es una tecla
            else x += Theme.keyCap(g, k, x, y, c) + 6;
        }
    }

    @Override protected void paintScene(Graphics2D g, int w, int h) {
        Theme.glowText(g, page == 0 ? "INSTRUCCIONES" : "CAMPAÑA Y PODERES", w / 2, 62, Theme.font(40f), Theme.CYAN);
        if (page == 0) pageControls(g); else pageCampaign(g, w);
    }

    private void pageControls(Graphics2D g) {
        Font title = Theme.font(18f), body = Theme.font(13f);
        Theme.text(g, "CONTROLES", 48, 100, title, Theme.YELLOW);
        Theme.text(g, "UN JUGADOR", 48, 124, Theme.font(12f), Theme.DIM);
        row(g, "MOVER", 130, Theme.CYAN, "←", "→", "ó", "A", "D");
        row(g, "DISPARAR", 162, Theme.CYAN, "ESPACIO");
        row(g, "CARGADO (MANTENER)", 194, Theme.CYAN, "Z");
        row(g, "BOMBA", 226, Theme.CYAN, "X");
        row(g, "ESQUIVA", 258, Theme.CYAN, "C");
        Theme.text(g, "DOS JUGADORES (COOPERATIVO)", 48, 306, Theme.font(12f), Theme.DIM);
        row(g, "J1 MOVER · DISPARAR", 312, Theme.P1, "A", "D", "F");
        row(g, "J1 CARGA·BOMBA·ESQ.", 344, Theme.P1, "Q", "E", "R");
        row(g, "J2 MOVER · DISPARAR", 376, Theme.P2, "←", "→", "ESPACIO");
        row(g, "J2 CARGA·BOMBA·ESQ.", 408, Theme.P2, "↑", "ENTER", "↓");
        row(g, "PAUSA", 448, Theme.GREEN, "ESC", "ó", "P");
        Theme.text(g, "LAS HABILIDADES DE CARGA, BOMBA Y ESQUIVA SE ACTIVAN CON CÁPSULAS (VER PÁGINA 2).", 48, 500, Theme.font(11f), Theme.DIM);

        Theme.text(g, "ENEMIGOS", 440, 100, title, Theme.YELLOW);
        AlienType[] types = {AlienType.SQUID, AlienType.CRAB, AlienType.OCTOPUS, AlienType.ARMORED};
        String[] desc = {"30 PUNTOS", "20 PUNTOS", "10 PUNTOS", "50 PUNTOS · 2 IMPACTOS"};
        for (int i = 0; i < types.length; i++) {
            AlienType t = types[i];
            g.drawImage(ctx.resources().getImage("/images/" + t.getSprite() + "_1.png"), 450 + (36 - t.getWidth()) / 2, 118 + i * 38, null);
            Theme.text(g, "=  " + desc[i], 508, 138 + i * 38, body, Theme.TEXT);
        }
        g.drawImage(ctx.resources().getImage("/images/ufo.png"), 450, 276, null);
        Theme.text(g, "=  OVNI: 50 · 100 · 150 · 300", 508, 292, body, Theme.TEXT);
        Theme.text(g, "   Y SIEMPRE SUELTA UN BONUS", 508, 314, Theme.font(11f), Theme.DIM);
        g.drawImage(ctx.resources().getImage("/images/drone_1.png"), 454, 338, null);
        Theme.text(g, "=  DRON: 25 PUNTOS (LO LANZA EL PORTADOR)", 508, 356, Theme.font(11f), Theme.TEXT);

        Font tip = Theme.font(11f);
        Theme.text(g, "· SI LOS ALIENÍGENAS LLEGAN A LAS NAVES, TERMINA LA PARTIDA.", 48, 580, tip, Theme.DIM);
        Theme.text(g, "· LOS ESCUDOS DE PIEDRA SE DESGASTAN CON CUALQUIER DISPARO; SE RECONSTRUYEN EN CADA OLEADA Y ANTES DE CADA JEFE.", 48, 598, tip, Theme.DIM);
        Theme.text(g, "· SOLO SE CONSERVAN LOS RÉCORDS Y TU MEJOR AVANCE DE CAMPAÑA: LA PARTIDA EN CURSO NO SE GUARDA.", 48, 616, tip, Theme.YELLOW);
    }

    private void pageCampaign(Graphics2D g, int w) {
        Font title = Theme.font(16f), tip = Theme.font(11f);
        Theme.text(g, "CAMPAÑA", 48, 96, title, Theme.YELLOW);
        Theme.text(g, "CADA SECTOR = 5 OLEADAS + 1 JEFE. LA BARRA DE PROGRESO DEL HUD MUESTRA CUÁNTO FALTA PARA EL JEFE.", 48, 118, tip, Theme.TEXT);
        Theme.text(g, "DERROTA AL JEFE PARA AVANZAR: VERÁS LA VICTORIA DEL SECTOR, TUS RECOMPENSAS Y ELEGIRÁS CUÁNDO CONTINUAR.", 48, 136, tip, Theme.TEXT);
        int y = 150;
        for (BossType b : BossType.values()) {
            BufferedImage img = ctx.resources().getImage(b.getSpritePath(1));
            int ih = 30, iw = img.getWidth() * ih / img.getHeight();
            g.drawImage(img, 48, y + (36 - ih) / 2, iw, ih, null);
            Theme.text(g, b.getLabel(), 150, y + 14, Theme.font(13f), new Color(b.getRgb()));
            Theme.text(g, b.getSubtitle(), 150, y + 30, Theme.font(10f), Theme.TEXT);
            y += 40;
        }
        Theme.text(g, "PODERES", 48, 296, title, Theme.YELLOW);
        PowerUpType[] all = PowerUpType.values();
        for (int i = 0; i < all.length; i++) {
            PowerUpType t = all[i];
            int col = i % 2 == 0 ? 48 : 410, row = i / 2, py = 312 + row * 58;
            g.drawImage(ctx.resources().getImage(t.getSpritePath()), col, py, null);
            Theme.text(g, t.getLabel() + (t.isTimed() ? "  ·  " + (int) t.getDuration() + " S" : ""), col + 44, py + 12, Theme.font(12f), new Color(t.getRgb()));
            Theme.text(g, t.getHelp(), col + 44, py + 26, Theme.font(9f), Theme.TEXT);
            String how = switch (t) {
                case CHARGE -> "TECLA Z (J1 Q · J2 ↑) · SOLO TÚ";
                case BOMB -> "TECLA X (J1 E · J2 ENTER) · EQUIPO";
                case DASH -> "TECLA C (J1 R · J2 ↓) · RECARGA 2,5 S · SOLO TÚ";
                case TEAM -> "AUTOMÁTICO · EQUIPO";
                case LIFE -> "AUTOMÁTICO · EQUIPO (REVIVE AL COMPAÑERO)";
                default -> "AUTOMÁTICO · SOLO TÚ";
            };
            Theme.text(g, how, col + 44, py + 39, Theme.font(9f), Theme.DIM);
        }
        Theme.text(g, "· DISPARO CARGADO NO SE ACUMULA CON RÁPIDO NI TRIPLE: EL ÚLTIMO QUE RECOJAS REEMPLAZA A LOS OTROS.", 48, 560, tip, Theme.DIM);
        Theme.text(g, "· LOS PODERES AVANZADOS CAEN DESDE EL SECTOR 2; EN DIFÍCIL Y EN SECTORES ALTOS CAEN CON MÁS FRECUENCIA.", 48, 578, tip, Theme.DIM);
        Theme.text(g, "· LOS JEFES AVISAN CADA ATAQUE PELIGROSO CON LUCES ROJAS Y SONIDO: APRENDE EL PATRÓN Y ESQUIVA.", 48, 596, tip, Theme.DIM);
        Theme.text(g, "· SOLO SE CONSERVAN LOS RÉCORDS Y EL MEJOR AVANCE: LA PARTIDA EN CURSO NO SE GUARDA.", 48, 614, tip, Theme.YELLOW);
    }
}

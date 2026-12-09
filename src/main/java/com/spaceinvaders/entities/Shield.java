package com.spaceinvaders.entities;

import java.awt.geom.Rectangle2D;

/**
 * Escudo protector formado por una malla de celdas; cada celda tiene resistencia 0..3.
 * Los proyectiles (propios y enemigos) dañan las celdas que golpean y sus vecinas, de modo que el
 * escudo se deteriora progresivamente y desaparece cuando su resistencia total llega a cero.
 */
public class Shield extends Entity {
    public static final int COLS = 11, ROWS = 8, CELL = 6, CELL_HP = 3;
    private static final String[] SHAPE = {
        "..XXXXXXX..", ".XXXXXXXXX.", "XXXXXXXXXXX", "XXXXXXXXXXX",
        "XXXXXXXXXXX", "XXXXXXXXXXX", "XXXX...XXXX", "XXX.....XXX"};

    private final int[][] hp = new int[ROWS][COLS];
    private final int maxResistance;

    public Shield(double x, double y) {
        super(x, y, COLS * CELL, ROWS * CELL);
        int total = 0;
        for (int r = 0; r < ROWS; r++)
            for (int c = 0; c < COLS; c++)
                if (SHAPE[r].charAt(c) == 'X') { hp[r][c] = CELL_HP; total += CELL_HP; }
        maxResistance = total;
    }

    public int getCellHp(int row, int col) { return hp[row][col]; }
    public Rectangle2D.Double cellBounds(int row, int col) { return new Rectangle2D.Double(x + col * CELL, y + row * CELL, CELL, CELL); }

    /** Resistencia restante (suma de la vida de todas las celdas). */
    public int getResistance() {
        int s = 0;
        for (int[] row : hp) for (int v : row) s += v;
        return s;
    }
    public int getMaxResistance() { return maxResistance; }
    public boolean isDestroyed() { return getResistance() <= 0; }

    /**
     * Intenta absorber un proyectil. Selecciona la celda viva intersectada más cercana al frente del proyectil.
     * @return true si el proyectil impactó y fue absorbido
     */
    public boolean absorb(Projectile p) {
        if (isDestroyed() || !getBounds().intersects(p.getBounds())) return false;
        Rectangle2D.Double pb = p.getBounds();
        int bestR = -1, bestC = -1;
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                if (hp[r][c] <= 0 || !cellBounds(r, c).intersects(pb)) continue;
                boolean better = bestR < 0 || (p.isMovingUp() ? r > bestR : r < bestR);
                if (better) { bestR = r; bestC = c; }
            }
        }
        if (bestR < 0) return false;           // atraviesa un hueco del escudo
        int back = p.isMovingUp() ? 1 : -1;     // celda "detrás" del impacto (en la dirección del disparo)
        damage(bestR, bestC, 2);
        damage(bestR, bestC - 1, 1);
        damage(bestR, bestC + 1, 1);
        damage(bestR - back, bestC, 1);
        p.deactivate();
        return true;
    }

    /** Un alienígena que toca el escudo destruye todas las celdas que solapa. */
    public boolean crush(Rectangle2D.Double rect) {
        boolean any = false;
        for (int r = 0; r < ROWS; r++)
            for (int c = 0; c < COLS; c++)
                if (hp[r][c] > 0 && cellBounds(r, c).intersects(rect)) { hp[r][c] = 0; any = true; }
        return any;
    }

    private void damage(int r, int c, int amount) {
        if (r < 0 || r >= ROWS || c < 0 || c >= COLS) return;
        hp[r][c] = Math.max(0, hp[r][c] - amount);
    }

    @Override public void update(double dt) { /* los escudos son estáticos */ }
}

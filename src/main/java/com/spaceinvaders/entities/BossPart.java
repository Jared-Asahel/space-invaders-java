package com.spaceinvaders.entities;

import java.awt.geom.Rectangle2D;

/**
 * Zona especial de un jefe (punto débil o componente): torretas del Destructor, hangar del Portador, núcleo del
 * Núcleo y del Leviatán, y los pilares que sostienen el escudo del Leviatán. Sus coordenadas son relativas al sprite.
 */
public class BossPart {
    public enum Kind { TURRET_L, TURRET_R, HANGAR, CORE, PYLON_L, PYLON_R }

    private final Kind kind;
    private final double relX, relY;
    private final int w, h, maxHp;
    private int hp;

    public BossPart(Kind kind, double relX, double relY, int w, int h, int maxHp) {
        this.kind = kind; this.relX = relX; this.relY = relY; this.w = w; this.h = h; this.maxHp = maxHp; this.hp = maxHp;
    }

    public Kind getKind() { return kind; }
    public int getHp() { return hp; }
    public int getMaxHp() { return maxHp; }
    /** Las torretas y los pilares se destruyen; el hangar y el núcleo son zonas permanentes (maxHp 0). */
    public boolean isDestroyable() { return maxHp > 0; }
    public boolean isAlive() { return !isDestroyable() || hp > 0; }
    public void damage(int d) { if (isDestroyable()) hp = Math.max(0, hp - d); }
    public void restore(double fraction) { if (isDestroyable()) hp = Math.max(1, (int) Math.round(maxHp * fraction)); }
    public Rectangle2D.Double bounds(Boss b) { return new Rectangle2D.Double(b.getX() + relX, b.getY() + relY, w, h); }
    public double getRelX() { return relX; }
    public double getRelY() { return relY; }
    public int getW() { return w; }
    public int getH() { return h; }
}

package com.spaceinvaders.entities;

import java.awt.geom.Rectangle2D;

/** Clase base de todo objeto del juego con posición y tamaño (coordenadas lógicas del campo). */
public abstract class Entity {
    protected double x, y;
    protected final int width, height;
    protected boolean active = true;

    protected Entity(double x, double y, int width, int height) {
        this.x = x; this.y = y; this.width = width; this.height = height;
    }

    public double getX() { return x; }
    public double getY() { return y; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public double getCenterY() { return y + height / 2.0; }
    public double getCenterX() { return x + width / 2.0; }
    public boolean isActive() { return active; }
    public void deactivate() { active = false; }
    public Rectangle2D.Double getBounds() { return new Rectangle2D.Double(x, y, width, height); }

    /** Avanza la entidad {@code dt} segundos. */
    public abstract void update(double dt);
}

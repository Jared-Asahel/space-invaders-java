package com.spaceinvaders.entities;

import com.spaceinvaders.config.GameConfig;

/** Proyectil disparado por un jugador (con su índice) o por un alienígena. */
public class Projectile extends Entity {
    public enum Owner { PLAYER, ENEMY }

    private final Owner owner;
    private final int ownerId;           // 0/1 = jugador; -1 = enemigo
    private final double vx, vy;
    private double age;
    private int damage = 1;                          // daño contra jefes (los aliens siempre reciben 1 impacto)
    private int pierceLeft;                          // objetivos que aún puede atravesar (disparo cargado)
    private double charge;                           // 0..1 para dibujar el disparo cargado
    private final java.util.Set<Object> already = java.util.Collections.newSetFromMap(new java.util.IdentityHashMap<>());

    public Projectile(double x, double y, double vx, double vy, Owner owner) {
        this(x, y, vx, vy, owner, owner == Owner.PLAYER ? 0 : -1);
    }

    public Projectile(double x, double y, double vx, double vy, Owner owner, int ownerId) {
        super(x, y, 6, 15);
        this.vx = vx; this.vy = vy; this.owner = owner; this.ownerId = ownerId;
    }

    /** Disparo cargado de un jugador: ancho, atraviesa {@code pierce} objetivos y hace {@code damage} a un jefe. */
    public Projectile(double x, double y, double vx, double vy, int ownerId, int width, int height, int pierce, int damage, double charge) {
        super(x, y, width, height);
        this.vx = vx; this.vy = vy; this.owner = Owner.PLAYER; this.ownerId = ownerId;
        this.pierceLeft = pierce; this.damage = damage; this.charge = charge;
    }

    public int getDamage() { return damage; }
    public boolean isPiercing() { return pierceLeft > 0; }
    public double getCharge() { return charge; }
    /** Registra que ya golpeó a {@code target}; devuelve false si ya lo había golpeado (evita golpes repetidos). */
    public boolean markHit(Object target) { return already.add(target); }
    private boolean landed;
    /** Marca que este disparo acertó a algo (para la precisión); devuelve true solo la primera vez. */
    public boolean markLanded() { if (landed) return false; landed = true; return true; }
    /** Consume un atravesado; al agotarse el proyectil se desactiva. */
    public void consumePierce() { if (--pierceLeft <= 0) { pierceLeft = 0; active = false; } }
    public Owner getOwner() { return owner; }
    public int getOwnerId() { return ownerId; }
    public boolean isMovingUp() { return vy < 0; }
    public double getAge() { return age; }
    public double getVx() { return vx; }
    public double getVy() { return vy; }

    @Override public void update(double dt) {
        x += vx * dt; y += vy * dt; age += dt;
        if (y + height < GameConfig.HUD_HEIGHT || y > GameConfig.GROUND_Y || x < -width || x > GameConfig.WIDTH) active = false;
    }
}

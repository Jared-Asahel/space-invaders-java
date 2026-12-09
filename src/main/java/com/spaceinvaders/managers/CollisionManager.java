package com.spaceinvaders.managers;

import com.spaceinvaders.entities.*;

import java.awt.geom.Rectangle2D;
import java.util.List;

/**
 * Detección y resolución de colisiones: proyectiles contra escudos, aliens, OVNI y jugadores, y jugadores
 * contra cápsulas de bonus. Modifica el estado de las entidades y avisa a un {@link Handler}, que se encarga
 * de puntos, sonidos y efectos (separación lógica / presentación).
 */
public class CollisionManager {

    /** Receptor de eventos de colisión (lo implementa el motor de juego). */
    public interface Handler {
        void onAlienHit(Alien alien, boolean destroyed, Projectile by);
        void onUfoDestroyed(Ufo ufo, Projectile by);
        void onPlayerHit(Player player, Projectile p);
        void onShieldHit(Shield shield, Projectile p);
        void onBulletsClash(Projectile a, Projectile b);
        void onPickup(Player player, PowerUp powerUp);
        /** Un disparo del jugador alcanzó al jefe: {@code damage} > 0 si contó, 0 si estaba protegido (escudo, entrada o cambio de fase). */
        default void onBossHit(Boss boss, Projectile by, Boss.Hit hit) { }
        default void onSatelliteHit(Satellite s, Projectile by) { }
        default void onGeneratorHit(Generator g, Projectile by, boolean destroyed) { }
        default void onHazardDestroyed(Hazard hz, Projectile by) { }
        default void onHazardHit(Hazard hz, Player p) { }
        default void onDroneDestroyed(Drone drone, Projectile by) { }
        default void onDroneRam(Drone drone, Player player) { }
    }

    public void process(List<Projectile> bullets, List<Alien> aliens, Ufo ufo, List<Player> players, List<Shield> shields, Handler h) {
        // 1) Choque entre disparos del jugador y enemigos (se anulan mutuamente)
        for (Projectile pb : bullets) {
            if (!pb.isActive() || pb.getOwner() != Projectile.Owner.PLAYER) continue;
            for (Projectile eb : bullets) {
                if (eb.isActive() && eb.getOwner() == Projectile.Owner.ENEMY && pb.getBounds().intersects(eb.getBounds())) {
                    eb.deactivate(); h.onBulletsClash(pb, eb);
                    if (pb.isPiercing()) continue;          // el disparo cargado destruye el proyectil enemigo y sigue
                    pb.deactivate();
                    break;
                }
            }
        }
        for (Projectile b : bullets) {
            if (!b.isActive()) continue;
            // 2) Escudos: bloquean disparos de ambos bandos
            boolean absorbed = false;
            boolean ghost = b.getOwner() == Projectile.Owner.PLAYER && b.isPiercing();      // el disparo cargado atraviesa también los escudos propios
            if (!ghost) for (Shield s : shields) {
                if (!s.isDestroyed() && s.absorb(b)) { h.onShieldHit(s, b); absorbed = true; break; }
            }
            if (absorbed) continue;
            if (b.getOwner() == Projectile.Owner.PLAYER) {
                // 3) Disparo del jugador contra alienígenas y OVNI
                for (Alien a : aliens) {
                    if (a.isActive() && a.getBounds().intersects(b.getBounds())) {
                        if (b.isPiercing()) {                                  // disparo cargado: atraviesa varios enemigos
                            if (!b.markHit(a)) continue;
                            boolean dead = a.hit();
                            if (!dead && b.getDamage() >= 3) dead = a.hit();   // y remata a los blindados
                            h.onAlienHit(a, dead, b);
                            b.consumePierce();
                            if (!b.isActive()) break;
                            continue;
                        }
                        b.deactivate();
                        h.onAlienHit(a, a.hit(), b);
                        break;
                    }
                }
                if (b.isActive() && ufo != null && ufo.isActive() && ufo.getBounds().intersects(b.getBounds())) {
                    if (!b.isPiercing() || b.markHit(ufo)) {
                        if (b.isPiercing()) b.consumePierce(); else b.deactivate();
                        ufo.deactivate(); h.onUfoDestroyed(ufo, b);
                    }
                }
            } else {
                // 4) Disparo enemigo contra los jugadores. Con escudo la burbuja es algo mayor y absorbe;
                //    con la invulnerabilidad posterior al daño el disparo atraviesa la nave.
                for (Player pl : players) {
                    if (!pl.isActive() || pl.isDashing()) continue;                 // la esquiva atraviesa los disparos
                    if (!pl.hasShield() && pl.isInvulnerable()) continue;
                    Rectangle2D.Double box = pl.getBounds();
                    if (pl.hasShield()) box = new Rectangle2D.Double(box.x - 8, box.y - 8, box.width + 16, box.height + 16);
                    if (box.intersects(b.getBounds())) {
                        b.deactivate();
                        h.onPlayerHit(pl, b);
                        break;
                    }
                }
            }
        }
    }

    /** Disparos del jugador contra el jefe: cuentan según la zona alcanzada (componentes, casco, escudo); el cargado se detiene en el jefe. */
    public void processBoss(List<Projectile> bullets, Boss boss, Handler h) {
        if (boss == null || boss.isDefeated()) return;
        for (Projectile b : bullets) {
            if (!b.isActive() || b.getOwner() != Projectile.Owner.PLAYER) continue;
            if (!boss.hitTest(b.getBounds())) continue;
            Boss.Hit hit = boss.takeHit(b.getBounds(), b.getDamage(), b.getOwnerId());
            b.deactivate();
            h.onBossHit(boss, b, hit);
        }
    }

    /**
     * Objetivos alternativos y peligros ambientales: los disparos enemigos dañan al satélite, los del jugador dañan
     * generadores (el cargado atraviesa) y destruyen meteoros; un meteoro que toca una nave la daña.
     */
    public void processObjectives(List<Projectile> bullets, Satellite sat, List<Generator> gens, List<Hazard> hazards, List<Player> players, Handler h) {
        for (Projectile b : bullets) {
            if (!b.isActive()) continue;
            if (b.getOwner() == Projectile.Owner.ENEMY) {
                if (sat != null && sat.isActive() && sat.getBounds().intersects(b.getBounds())) { b.deactivate(); h.onSatelliteHit(sat, b); }
                continue;
            }
            for (Generator g : gens) {
                if (!g.isActive() || !g.getBounds().intersects(b.getBounds())) continue;
                if (b.isPiercing()) { if (!b.markHit(g)) continue; b.consumePierce(); } else b.deactivate();
                h.onGeneratorHit(g, b, g.hit(b.getDamage()));
                if (!b.isActive()) break;
            }
            if (!b.isActive()) continue;
            for (Hazard hz : hazards) {
                if (!hz.isActive() || hz.isWarning() || !hz.getBounds().intersects(b.getBounds())) continue;
                if (b.isPiercing()) { if (!b.markHit(hz)) continue; b.consumePierce(); } else b.deactivate();
                hz.deactivate();
                h.onHazardDestroyed(hz, b);
                if (!b.isActive()) break;
            }
        }
        for (Hazard hz : hazards) {
            if (!hz.isActive() || hz.isWarning()) continue;
            for (Player pl : players) {
                if (pl.isActive() && !pl.isDashing() && pl.getBounds().intersects(hz.getBounds())) { hz.deactivate(); h.onHazardHit(hz, pl); break; }
            }
        }
    }

    /** Drones: los disparos los destruyen (el cargado atraviesa varios) y, al tocar una nave, la dañan. */
    public void processDrones(List<Projectile> bullets, List<Drone> drones, List<Player> players, Handler h) {
        for (Projectile b : bullets) {
            if (!b.isActive() || b.getOwner() != Projectile.Owner.PLAYER) continue;
            for (Drone d : drones) {
                if (!d.isActive() || d.isLaunching() || !d.getBounds().intersects(b.getBounds())) continue;
                if (b.isPiercing()) { if (!b.markHit(d)) continue; b.consumePierce(); } else b.deactivate();
                d.deactivate();
                h.onDroneDestroyed(d, b);
                if (!b.isActive()) break;
            }
        }
        for (Drone d : drones) {
            if (!d.isActive() || d.isLaunching()) continue;
            for (Player pl : players) {
                if (pl.isActive() && !pl.isDashing() && pl.getBounds().intersects(d.getBounds())) {
                    d.deactivate();
                    h.onDroneRam(d, pl);
                    break;
                }
            }
        }
    }

    /** Un jugador recoge una cápsula al tocarla. */
    public void processPickups(List<PowerUp> pickups, List<Player> players, Handler h) {
        for (PowerUp pu : pickups) {
            if (!pu.isActive()) continue;
            for (Player pl : players) {
                if (pl.isActive() && pl.getBounds().intersects(pu.getBounds())) {
                    pu.deactivate();
                    h.onPickup(pl, pu);
                    break;
                }
            }
        }
    }
}

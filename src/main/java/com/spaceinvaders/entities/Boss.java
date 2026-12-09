package com.spaceinvaders.entities;

import com.spaceinvaders.config.Difficulty;
import com.spaceinvaders.config.GameConfig;

import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

/**
 * Jefe de la campaña. Lleva su propia máquina de estados: entrada, combate con tres fases de ataque (cambian al
 * bajar al 66 % y al 33 % de vida) y derrota. Cada ataque peligroso se ANUNCIA antes (tiempo de aviso que la GUI
 * muestra con luces y sonido) y los patrones de cada fase siguen un ciclo fijo, de modo que se pueden aprender.
 *
 * <p>No conoce Swing ni el motor: para disparar, lanzar drones o crear láseres usa la interfaz {@link World}.</p>
 *
 * <p>Dificultad: la vida crece con el sector, la dificultad elegida y el modo cooperativo (×1,7); la velocidad y
 * la cadencia aumentan gradualmente con el sector, y a partir del sector 4 (segunda vuelta de jefes) se suman
 * ataques nuevos a cada patrón. En cooperativo, el jefe dispara algo más SOLO mientras ambos jugadores siguen vivos.</p>
 */
public class Boss extends Entity {
    public enum State { ENTERING, ACTIVE, DEFEATED }
    public enum Attack { FAN, AIMED_BURST, AIMED_TRIO, BEAM, DRONES, SWARM, RING }
    public enum Signal { TELEGRAPH, PHASE, SHIELD_UP, SHIELD_DOWN }

    /**
     * Resultado de un impacto del jugador. {@code zone} dice dónde cayó (CASCO, ARMADURA, TORRETA, HANGAR, NÚCLEO, PILAR, ESCUDO);
     * {@code sync} indica un golpe sincronizado de ambos jugadores (daño ×2); {@code destroyed} es el componente que cayó, si alguno.
     */
    public record Hit(boolean applied, int damage, String zone, boolean sync, BossPart destroyed) {
        static final Hit BLOCKED = new Hit(false, 0, "ESCUDO", false, null);
    }
    /** Ventana (s) en la que dos impactos de jugadores distintos cuentan como sincronizados en cooperativo. */
    public static final double SYNC_WINDOW = 0.4;
    /** Tiempo (s) que el hangar del Portador queda abierto tras lanzar drones; y ventana de pilares del Leviatán. */
    public static final double HANGAR_OPEN = 1.6, PYLON_WINDOW = 7.0, EXPOSED_TIME = 9.0;

    /** Lo que el jefe necesita del mundo de juego (lo implementa el motor). */
    public interface World {
        void bullet(double x, double y, double vx, double vy);
        void beam(double x, double warnSeconds, double activeSeconds);
        /** Lanza hasta {@code n} drones; devuelve cuántos salieron realmente (hay un tope de drones vivos). */
        int drones(int n, double x, double y, boolean vFormation);
        /** Jugador al que apuntar (vivo); null si no queda ninguno. */
        Player pickTarget();
        int aliveCount();
        int playerCount();
        void signal(Signal s);
    }

    public static final double ENTER_TIME = 2.8, PHASE_PAUSE = 1.2;
    private static final int HIT_INSET_X = 8, HIT_INSET_Y = 6;

    private final BossType type;
    private final int sector, tier, maxHp, players;
    private final double speedScale, intervalScale, bulletScale;
    private int hp, phase = 1, attackIndex, burstLeft, burstShots;
    private State state = State.ENTERING;
    private double age, hitFlash, dir = 1, attackTimer, telegraphTime, telegraphTotal, transition, burstTimer, burstFixedX;
    private Attack telegraph;
    private Player burstTarget;
    private boolean phaseChanged, coreOpen = true, ringFlip;
    private double coreTimer, homeX, drift;
    private final List<BossPart> parts = new ArrayList<>();
    private final List<BossPart> destroyedQueue = new ArrayList<>();
    private final double[] lastHit = {-10, -10};
    private double carry, hangarOpen, pylonWindow, exposed;
    private boolean enraged, pylonShield;
    private boolean syncQueued;

    public Boss(BossType type, int sector, Difficulty diff, int players) {
        super((GameConfig.WIDTH - type.getWidth()) / 2.0, -type.getHeight(), type.getWidth(), type.getHeight());
        this.type = type; this.sector = Math.max(1, sector); this.players = players;
        this.tier = this.sector <= 4 ? 0 : (this.sector - 2) / 3;      // el infinito (sector 5+) repite jefes con tier creciente
        double hpScale = diff.getBossHpMultiplier() * (1 + 0.25 * (this.sector - 1)) * (players == 2 ? 1.7 : 1.0);
        this.maxHp = Math.max(20, (int) Math.round(type.getBaseHp() * hpScale));
        this.hp = maxHp;
        this.speedScale = Math.min(1.8, 1 + 0.12 * (this.sector - 1)) * diff.getSpeedMultiplier();
        this.intervalScale = Math.max(0.6, Math.pow(0.94, this.sector - 1)) * diff.getFireIntervalMultiplier();
        this.bulletScale = Math.min(1.5, 1 + 0.06 * (this.sector - 1));
        this.homeX = x;
        this.coreTimer = shieldTime();
        this.coreOpen = type != BossType.CORE;            // el Núcleo entra con el escudo puesto
        if (type == BossType.CORE) coreOpen = false;
        buildParts();
        if (type == BossType.LEVIATHAN) pylonShield = true;   // el Leviatán entra protegido por sus pilares
    }

    private void buildParts() {
        int pieceHp = Math.max(4, (int) Math.round(maxHp * (type == BossType.LEVIATHAN ? 0.15 : 0.14)));
        switch (type) {
            case DESTRUCTOR -> {
                parts.add(new BossPart(BossPart.Kind.TURRET_L, 30, 38, 36, 22, pieceHp));
                parts.add(new BossPart(BossPart.Kind.TURRET_R, 84, 38, 36, 22, pieceHp));
            }
            case CARRIER -> parts.add(new BossPart(BossPart.Kind.HANGAR, 48, 38, 72, 22, 0));
            case CORE -> parts.add(new BossPart(BossPart.Kind.CORE, 34, 27, 36, 36, 0));
            case LEVIATHAN -> {
                parts.add(new BossPart(BossPart.Kind.PYLON_L, 12, 6, 30, 66, pieceHp));
                parts.add(new BossPart(BossPart.Kind.PYLON_R, 156, 6, 30, 66, pieceHp));
                parts.add(new BossPart(BossPart.Kind.CORE, 81, 30, 36, 36, 0));
            }
        }
    }

    // ------------------------------------------------------------------ lectura (GUI y pruebas)
    public BossType getType() { return type; }
    public String getName() { return type.getLabel(); }
    public int getSector() { return sector; }
    public int getTier() { return tier; }
    public int getHp() { return hp; }
    public int getMaxHp() { return maxHp; }
    public int getPhase() { return phase; }
    public State getState() { return state; }
    public double getAge() { return age; }
    public double getHitFlash() { return hitFlash; }
    public boolean isEntering() { return state == State.ENTERING; }
    public boolean isDefeated() { return state == State.DEFEATED; }
    public double getEnterProgress() { return state == State.ENTERING ? Math.min(1, age / ENTER_TIME) : 1; }
    public Attack getTelegraph() { return telegraph; }
    /** Avance del aviso actual de 0 a 1 (1 = el ataque sale ya). */
    public double getTelegraphProgress() { return telegraph == null || telegraphTotal <= 0 ? 0 : 1 - telegraphTime / telegraphTotal; }
    public boolean isInTransition() { return transition > 0; }
    /** Escudo activo (invulnerable salvo en pilares): ciclo del Núcleo o pilares en pie del Leviatán. */
    public boolean isShielded() {
        if (state != State.ACTIVE) return false;
        return (type == BossType.CORE && !coreOpen) || (type == BossType.LEVIATHAN && pylonShield);
    }
    public List<BossPart> getParts() { return parts; }
    public BossPart getPart(BossPart.Kind k) { for (BossPart p : parts) if (p.getKind() == k) return p; return null; }
    public boolean isHangarOpen() { return hangarOpen > 0; }
    public boolean isEnraged() { return enraged; }
    /** Destructor: su casco tiene armadura (daño reducido) mientras le quede alguna torreta. */
    public boolean isArmored() { return type == BossType.DESTRUCTOR && turretsAlive() > 0; }
    /** Leviatán: segundos que quedan para destruir el otro pilar (0 si no hay ventana). */
    public double getPylonWindow() { return pylonWindow; }
    /** Leviatán: segundos que le quedan al escudo caído (núcleo expuesto). */
    public double getExposedTime() { return exposed; }
    /** Componentes destruidos desde la última consulta (para efectos y puntos). */
    public List<BossPart> drainDestroyed() { List<BossPart> l = new ArrayList<>(destroyedQueue); destroyedQueue.clear(); return l; }
    private int turretsAlive() { int n = 0; for (BossPart p : parts) if ((p.getKind() == BossPart.Kind.TURRET_L || p.getKind() == BossPart.Kind.TURRET_R) && p.isAlive()) n++; return n; }
    private boolean partAlive(BossPart.Kind k) { BossPart p = getPart(k); return p != null && p.isAlive(); }
    /** Núcleo: el escudo está a punto de cambiar de estado (parpadeo de aviso). */
    public boolean isShieldFlickering() {
        if (state != State.ACTIVE) return false;
        if (type == BossType.LEVIATHAN) return exposed > 0 && exposed < 1.2;
        return type == BossType.CORE && coreTimer < (coreOpen ? 0.9 : 1.0);
    }
    public int getFrame() { return ((int) (age * (type == BossType.CARRIER ? 5 : 3))) % 2 + 1; }
    public boolean isVulnerable() { return state == State.ACTIVE && transition <= 0 && !isShielded(); }

    /** Caja de colisión algo menor que el dibujo para que los impactos «justos» sean los que se ven. */
    @Override public Rectangle2D.Double getBounds() {
        return new Rectangle2D.Double(x + HIT_INSET_X, y + HIT_INSET_Y, width - 2 * HIT_INSET_X, height - 2 * HIT_INSET_Y);
    }
    public double getCenterY() { return y + height / 2.0; }

    /** @return true una sola vez tras cada cambio de fase */
    public boolean consumePhaseChange() { boolean c = phaseChanged; phaseChanged = false; return c; }

    // ------------------------------------------------------------------ daño
    /** Aplica daño si el jefe es vulnerable. @return true si el impacto contó */
    public boolean damage(int amount) {
        if (!isVulnerable() || amount <= 0) return false;
        hp = Math.max(0, hp - amount);
        hitFlash = 0.12;
        if (hp <= 0) { state = State.DEFEATED; telegraph = null; return true; }
        int np = hp * 3 > maxHp * 2 ? 1 : hp * 3 > maxHp ? 2 : 3;
        if (np > phase) {
            phase = np; phaseChanged = true; telegraph = null; burstLeft = 0;
            transition = PHASE_PAUSE;                      // pausa breve e invulnerable: el jugador respira y ve el cambio
            attackTimer = PHASE_PAUSE + 1.0; attackIndex = 0;
            if (type == BossType.CORE) { coreOpen = false; coreTimer = shieldTime(); }
            if (type == BossType.LEVIATHAN) rebuildPylons();     // cada fase vuelve a levantar el escudo: otra vez a coordinarse
        }
        return true;
    }

    /** ¿El rectángulo (un disparo) toca al jefe o a alguno de sus componentes? */
    public boolean hitTest(Rectangle2D r) {
        if (getBounds().intersects(r)) return true;
        for (BossPart p : parts) if (p.bounds(this).intersects(r)) return true;
        return false;
    }

    /**
     * Impacto de un disparo del jugador con sus reglas: primero los componentes (torretas, pilares, hangar abierto, núcleo),
     * después el casco. El casco del Destructor tiene armadura mientras queden torretas; el Núcleo y el Leviatán rechazan
     * el disparo si el escudo está activo. En cooperativo, dos impactos de jugadores distintos en 0,4 s hacen ×2 (sincronizado).
     */
    public Hit takeHit(Rectangle2D shot, int baseDamage, int owner) {
        if (state != State.ACTIVE || transition > 0 || baseDamage <= 0) return Hit.BLOCKED;
        double mult = 1; boolean sync = false;
        if (players == 2 && owner >= 0 && owner < 2) {
            if (age - lastHit[1 - owner] <= SYNC_WINDOW) { mult = 2; sync = true; }
            lastHit[owner] = age;
        }
        double amount = baseDamage * mult;
        for (BossPart p : parts) {
            if (!p.isAlive() || !p.bounds(this).intersects(shot)) continue;
            switch (p.getKind()) {
                case TURRET_L, TURRET_R -> {
                    int d = (int) Math.max(1, Math.round(amount));
                    p.damage(d); hitFlash = 0.08;
                    hullDamage(amount * 0.3);                                   // la torreta también «salpica» al casco
                    if (!p.isAlive()) onPartDestroyed(p);
                    return new Hit(true, d, "TORRETA", sync, p.isAlive() ? null : p);
                }
                case PYLON_L, PYLON_R -> {
                    int d = (int) Math.max(1, Math.round(amount));
                    p.damage(d); hitFlash = 0.08;
                    if (!p.isAlive()) onPartDestroyed(p);
                    return new Hit(true, d, "PILAR", sync, p.isAlive() ? null : p);
                }
                case HANGAR -> {
                    if (hangarOpen > 0) return hullHit(amount * 3, "HANGAR", sync);      // punto débil: solo mientras lanza drones
                }
                case CORE -> {
                    if (!isShielded() && type != BossType.DESTRUCTOR) return hullHit(amount * 2, "NÚCLEO", sync);
                }
            }
        }
        if (!getBounds().intersects(shot)) return Hit.BLOCKED;
        if (isShielded()) return new Hit(false, 0, "ESCUDO", false, null);
        return hullHit(amount, turretsAlive() > 0 ? "ARMADURA" : "CASCO", sync);
    }

    private Hit hullHit(double amount, String zone, boolean sync) {
        int before = hp;
        hullDamage(amount);
        return new Hit(true, before - hp, zone, sync, null);
    }

    /** Daño al casco con armadura fraccionaria (acumula el resto para no perder impactos). */
    private void hullDamage(double amount) {
        double armor = type == BossType.DESTRUCTOR ? (turretsAlive() == 2 ? 0.5 : turretsAlive() == 1 ? 0.75 : 1.0) : 1.0;
        carry += amount * armor;
        int d = (int) carry;
        carry -= d;
        if (d > 0) damage(d);
    }

    private void onPartDestroyed(BossPart p) {
        destroyedQueue.add(p);
        switch (p.getKind()) {
            case TURRET_L, TURRET_R -> { if (turretsAlive() == 0) { enraged = true; } }
            case PYLON_L, PYLON_R -> {
                boolean other = partAlive(p.getKind() == BossPart.Kind.PYLON_L ? BossPart.Kind.PYLON_R : BossPart.Kind.PYLON_L);
                if (!other) { pylonShield = false; exposed = EXPOSED_TIME; pylonWindow = 0; }     // los dos a tiempo: el escudo cae
                else pylonWindow = PYLON_WINDOW;                                                   // empieza la cuenta atrás para el otro
            }
            default -> { }
        }
    }

    private void rebuildPylons() {
        for (BossPart p : parts) p.restore(1.0);
        pylonShield = true; exposed = 0; pylonWindow = 0;
    }

    // ------------------------------------------------------------------ ciclo de vida
    @Override public void update(double dt) { update(dt, null); }

    public void update(double dt, World w) {
        age += dt;
        if (hitFlash > 0) hitFlash -= dt;
        if (state == State.DEFEATED) return;
        if (state == State.ENTERING) {
            double k = Math.min(1, age / ENTER_TIME);
            y = -height + (type.getHomeY() + height) * (1 - Math.pow(1 - k, 3));
            if (k >= 1) { state = State.ACTIVE; attackTimer = 1.6; y = type.getHomeY(); }
            return;
        }
        if (transition > 0) { transition -= dt; move(dt, 0.3); return; }
        boolean telegraphing = telegraph != null;
        move(dt, telegraphing ? (type == BossType.CARRIER ? 0.5 : 0.0) : 1.0);   // los jefes se detienen al anunciar (salvo el Portador, que baja el ritmo)
        if (type == BossType.CORE) coreCycle(dt, w);
        if (hangarOpen > 0) hangarOpen -= dt;
        if (type == BossType.LEVIATHAN) pylonLogic(dt, w);
        if (w == null) return;
        stepBurst(dt, w);
        if (telegraph != null) {
            telegraphTime -= dt;
            if (telegraphTime <= 0) { Attack a = telegraph; telegraph = null; execute(a, w); attackTimer = interval(w); }
        } else {
            attackTimer -= dt;
            if (attackTimer <= 0 && burstLeft == 0) startTelegraph(next(), w);
        }
    }

    private void pylonLogic(double dt, World w) {
        if (exposed > 0) {
            exposed -= dt;
            if (exposed <= 0) { rebuildPylons(); if (w != null) w.signal(Signal.SHIELD_UP); }
        } else if (pylonWindow > 0) {
            pylonWindow -= dt;
            if (pylonWindow <= 0) {                              // no llegaste a tiempo: el pilar caído se repara a medias
                for (BossPart p : parts) if (!p.isAlive() && p.isDestroyable()) p.restore(0.5);
                if (w != null) w.signal(Signal.SHIELD_UP);
            }
        }
    }

    // ------------------------------------------------------------------ movimiento
    private void move(double dt, double factor) {
        double minX = GameConfig.FIELD_MARGIN, maxX = GameConfig.WIDTH - GameConfig.FIELD_MARGIN - width;
        switch (type) {
            case DESTRUCTOR -> {
                x += dir * new double[]{55, 75, 95}[phase - 1] * speedScale * factor * dt;
                if (x > maxX) { x = maxX; dir = -1; } else if (x < minX) { x = minX; dir = 1; }
                y = type.getHomeY();
            }
            case CARRIER -> {
                x += dir * new double[]{85, 110, 135}[phase - 1] * speedScale * factor * dt;
                if (x > maxX) { x = maxX; dir = -1; } else if (x < minX) { x = minX; dir = 1; }
                y = type.getHomeY() + Math.sin(age * 1.8) * 16;
            }
            case CORE, LEVIATHAN -> {
                homeX = (GameConfig.WIDTH - width) / 2.0;
                drift += dt * 0.55 * speedScale * (0.35 + 0.65 * factor);        // fase acumulada: sin saltos al anunciar un ataque
                x = homeX + Math.sin(drift) * (type == BossType.LEVIATHAN ? 60 : 80);
                y = type.getHomeY() + Math.sin(age * 1.1) * 7;
            }
        }
    }

    // ------------------------------------------------------------------ Núcleo: escudo / vulnerable
    private double shieldTime() { return new double[]{5.0, 4.0, 3.2}[phase - 1]; }
    private double openTime() { return new double[]{5.0, 4.5, 4.0}[phase - 1]; }

    private void coreCycle(double dt, World w) {
        coreTimer -= dt;
        if (coreTimer > 0) return;
        coreOpen = !coreOpen;
        coreTimer = coreOpen ? openTime() : shieldTime();
        attackTimer = Math.min(attackTimer, 0.9);          // al cambiar de estado ataca pronto con el patrón del nuevo estado
        telegraph = null;
        if (w != null) w.signal(coreOpen ? Signal.SHIELD_DOWN : Signal.SHIELD_UP);
    }

    // ------------------------------------------------------------------ patrones
    private Attack[] pattern() {
        return switch (type) {
            case DESTRUCTOR -> switch (phase) {
                case 1 -> tier >= 1 ? new Attack[]{Attack.FAN, Attack.AIMED_BURST} : new Attack[]{Attack.FAN};
                case 2 -> tier >= 1 ? new Attack[]{Attack.FAN, Attack.AIMED_BURST, Attack.BEAM} : new Attack[]{Attack.FAN, Attack.AIMED_BURST};
                default -> new Attack[]{Attack.BEAM, Attack.FAN, Attack.AIMED_BURST, Attack.FAN};
            };
            case CARRIER -> switch (phase) {
                case 1 -> tier >= 1 ? new Attack[]{Attack.DRONES, Attack.FAN} : new Attack[]{Attack.DRONES};
                case 2 -> new Attack[]{Attack.DRONES, Attack.FAN};
                default -> new Attack[]{Attack.SWARM, Attack.FAN, Attack.DRONES};
            };
            case LEVIATHAN -> switch (phase) {
                case 1 -> new Attack[]{Attack.FAN, Attack.DRONES, Attack.AIMED_TRIO};
                case 2 -> new Attack[]{Attack.AIMED_TRIO, Attack.BEAM, Attack.DRONES, Attack.AIMED_BURST};
                default -> new Attack[]{Attack.RING, Attack.BEAM, Attack.SWARM, Attack.FAN};
            };
            case CORE -> coreOpen
                    ? (phase == 1 && tier == 0 ? new Attack[]{Attack.RING} : new Attack[]{Attack.RING, Attack.AIMED_TRIO})
                    : (phase == 1 ? (tier >= 1 ? new Attack[]{Attack.AIMED_BURST, Attack.AIMED_TRIO} : new Attack[]{Attack.AIMED_BURST})
                                  : new Attack[]{Attack.AIMED_TRIO, Attack.AIMED_BURST});
        };
    }

    private Attack next() {
        Attack[] p = pattern();
        Attack a = p[attackIndex++ % p.length];
        if (type == BossType.DESTRUCTOR) {              // sin torreta izquierda no hay ráfaga apuntada; sin la derecha, no hay láser
            if (a == Attack.AIMED_BURST && !partAlive(BossPart.Kind.TURRET_L)) a = Attack.FAN;
            if (a == Attack.BEAM && !partAlive(BossPart.Kind.TURRET_R)) a = Attack.FAN;
        }
        return a;
    }

    private double interval(World w) {
        double base = switch (type) {
            case DESTRUCTOR -> new double[]{2.8, 2.2, 1.7}[phase - 1];
            case CARRIER -> new double[]{4.2, 3.5, 3.0}[phase - 1];
            case LEVIATHAN -> new double[]{2.6, 2.1, 1.8}[phase - 1];
            case CORE -> coreOpen ? new double[]{1.9, 1.7, 1.5}[phase - 1] : new double[]{2.2, 1.9, 1.6}[phase - 1];
        };
        double coop = players == 2 && w.aliveCount() == 2 ? 0.88 : 1.0;      // en cooperativo, más ritmo solo si ambos siguen vivos
        return base * intervalScale * coop * (enraged ? 0.8 : 1.0);          // sin torretas el Destructor se enfurece
    }

    private boolean boost(World w) { return players == 2 && w.aliveCount() == 2; }

    private void startTelegraph(Attack a, World w) {
        telegraph = a;
        telegraphTotal = telegraphTime = switch (a) {
            case SWARM -> 1.2;
            case BEAM -> 0.7;
            case DRONES -> 0.9;
            default -> 0.8;
        };
        w.signal(Signal.TELEGRAPH);
    }

    private double cx() { return x + width / 2.0; }
    private double muzzleY() { return y + height * 0.8; }

    private void execute(Attack a, World w) {
        double speed = Math.min(330, 185 * bulletScale);
        switch (a) {
            case FAN -> {
                int n = switch (type) { case CARRIER -> 3 + tier; default -> new int[]{5, 7, 9}[phase - 1] + 2 * tier; };
                if (boost(w)) n += 2;
                double step = Math.toRadians(type == BossType.CARRIER ? 18 : 13);
                boolean noL = type == BossType.DESTRUCTOR && !enraged && !partAlive(BossPart.Kind.TURRET_L);
                boolean noR = type == BossType.DESTRUCTOR && !enraged && !partAlive(BossPart.Kind.TURRET_R);
                for (int i = 0; i < n; i++) {
                    double ang = (i - (n - 1) / 2.0) * step;
                    if ((ang < -1e-6 && noL) || (ang > 1e-6 && noR)) continue;       // una torreta destruida deja de disparar su lado
                    w.bullet(cx() - 3, muzzleY(), Math.sin(ang) * speed, Math.cos(ang) * speed);
                }
            }
            case AIMED_BURST -> {
                burstTarget = w.pickTarget();
                burstLeft = (type == BossType.CORE ? 3 : 3) + (boost(w) ? 1 : 0) + (tier >= 1 ? 1 : 0);
                burstShots = burstLeft; burstTimer = 0;
            }
            case AIMED_TRIO -> {
                Player t = w.pickTarget();
                if (t == null) return;
                double base = Math.atan2(t.getCenterX() - cx(), (t.getY() - muzzleY()));
                double sp = Math.min(280, 200 * bulletScale);
                for (int i = -1; i <= 1; i++) {
                    double ang = base + i * Math.toRadians(13);
                    w.bullet(cx() - 3, muzzleY(), Math.sin(ang) * sp, Math.cos(ang) * sp);
                }
            }
            case BEAM -> {
                Player t = w.pickTarget();
                if (t == null) return;
                double bx = Math.max(GameConfig.FIELD_MARGIN, Math.min(GameConfig.WIDTH - GameConfig.FIELD_MARGIN - BossBeam.WIDTH, t.getCenterX() - BossBeam.WIDTH / 2.0));
                w.beam(bx, 0.95, 0.5);
                if (type == BossType.LEVIATHAN && phase >= 3 && boost(w)) {                       // jefe final, fase 3, 2 jugadores: segundo láser sobre el compañero
                    Player t2 = w.pickTarget();
                    if (t2 != null && t2 != t) w.beam(Math.max(GameConfig.FIELD_MARGIN, Math.min(GameConfig.WIDTH - GameConfig.FIELD_MARGIN - BossBeam.WIDTH, t2.getCenterX() - BossBeam.WIDTH / 2.0)), 0.95, 0.5);
                }
            }
            case DRONES -> {
                int n = (phase == 1 ? 2 : 3) + tier + (boost(w) ? 1 : 0);
                hangarOpen = HANGAR_OPEN;                                                          // el hangar queda abierto: punto débil
                if (w.drones(n, cx(), y + height * 0.7, false) == 0) execute(Attack.FAN, w);   // sin hueco para drones: dispara
            }
            case SWARM -> {
                int n = 5 + tier;
                hangarOpen = HANGAR_OPEN;
                if (w.drones(n, cx(), y + height * 0.7, true) == 0) execute(Attack.FAN, w);
            }
            case RING -> {
                int n = Math.min(24, new int[]{12, 14, 16}[phase - 1] + 2 * tier * 2);
                double off = (ringFlip ? Math.PI / n : 0) + (phase >= 3 ? age * 0.4 : 0);
                ringFlip = !ringFlip;
                double sp = Math.min(240, 150 * bulletScale);
                double cy = y + height / 2.0;
                for (int i = 0; i < n; i++) {
                    double ang = off + i * Math.PI * 2 / n;
                    w.bullet(cx() - 3, cy, Math.cos(ang) * sp, Math.sin(ang) * sp);
                }
            }
        }
    }

    private void stepBurst(double dt, World w) {
        if (burstLeft <= 0) return;
        burstTimer -= dt;
        if (burstTimer > 0) return;
        burstTimer = 0.3;
        burstLeft--;
        Player t = burstTarget != null && burstTarget.isActive() ? burstTarget : w.pickTarget();
        if (t == null) return;
        double sp = Math.min(290, 215 * bulletScale);
        double dx = t.getCenterX() - cx(), dy = t.getY() - muzzleY();
        double len = Math.max(1, Math.hypot(dx, dy));
        w.bullet(cx() - 3, muzzleY(), dx / len * sp, dy / len * sp);
        if (burstLeft == 0) attackTimer = Math.max(attackTimer, 0.3);
    }
}

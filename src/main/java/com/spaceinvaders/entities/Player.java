package com.spaceinvaders.entities;

import com.spaceinvaders.config.GameConfig;

import java.util.ArrayList;
import java.util.EnumMap;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;

/**
 * Nave de un jugador (índice 0 = J1, 1 = J2): movimiento limitado, cadencia, vidas, invulnerabilidad temporal
 * y habilidades especiales activas (escudo, disparo rápido, disparo triple) con sus temporizadores.
 */
public class Player extends Entity {
    /** Resultado de recibir un disparo. */
    public enum HitResult { DAMAGED, ABSORBED, IGNORED }

    public static final double SPEED = 340;
    public static final double BASE_COOLDOWN = 0.32, RAPID_COOLDOWN = 0.15;
    public static final double INVULNERABLE_TIME = 2.0;
    public static final int BASE_BULLETS = 3, RAPID_BULLETS = 5, TRIPLE_BULLETS = 6;
    public static final int SHIELD_CHARGES = 2;
    /** Compatibilidad con la versión anterior. */
    public static final int MAX_BULLETS = BASE_BULLETS;

    private final int index;
    private int lives;
    private double cooldown, invulnerable, moveDir, muzzle, shieldGrace;
    private int shieldCharges, score, kills, bombs;
    private double charge, dashTime, dashCooldown, dashDir, facing = 1;
    private boolean chargeReady;
    private final Map<PowerUpType, Double> timers = new EnumMap<>(PowerUpType.class);
    private final List<PowerUpType> expired = new ArrayList<>();
    private final Map<UpgradeType, Integer> upgrades = new EnumMap<>(UpgradeType.class);
    private final java.util.Set<UpgradeType> waveBuffs = EnumSet.noneOf(UpgradeType.class);

    public Player(int lives) { this(0, lives); }

    public static final double CHARGE_TIME = 1.0, CHARGE_MIN = 0.35;
    public static final double DASH_DURATION = 0.22, DASH_COOLDOWN = 2.5, DASH_SPEED = 3.2;

    public Player(int index, int lives) {
        super(0, GameConfig.PLAYER_Y, 45, 30);
        this.index = index;
        this.lives = lives;
        center();
    }

    public final void center() { x = (GameConfig.WIDTH - width) / 2.0; }
    public void setX(double x) { this.x = clamp(x); }
    private double clamp(double v) { return Math.max(GameConfig.FIELD_MARGIN, Math.min(GameConfig.WIDTH - GameConfig.FIELD_MARGIN - width, v)); }

    public int getIndex() { return index; }
    public int getLives() { return lives; }
    public int getScore() { return score; }
    public int getKills() { return kills; }
    public void addScore(int points) { score += points; }
    public void addKill() { kills++; }
    public void setMoveDirection(double dir) { moveDir = dir; }
    public double getMoveDirection() { return moveDir; }
    public double getMuzzle() { return muzzle; }

    @Override public void update(double dt) {
        if (moveDir != 0) facing = Math.signum(moveDir);
        if (dashTime > 0) { dashTime -= dt; x = clamp(x + dashDir * getSpeed() * DASH_SPEED * dt); }
        else x = clamp(x + moveDir * getSpeed() * dt);
        if (dashCooldown > 0) dashCooldown -= dt;
        if (cooldown > 0) cooldown -= dt;
        if (invulnerable > 0) invulnerable -= dt;
        if (muzzle > 0) muzzle -= dt;
        if (shieldGrace > 0) shieldGrace -= dt;
        for (var it = timers.entrySet().iterator(); it.hasNext(); ) {
            var e = it.next();
            double left = e.getValue() - dt;
            if (left <= 0) {
                if (e.getKey() == PowerUpType.SHIELD) shieldCharges = 0;
                expired.add(e.getKey());
                it.remove();
            } else e.setValue(left);
        }
    }

    // ------------------------------------------------------------ disparo
    public double getFireCooldown() { return (isActive(PowerUpType.RAPID) ? RAPID_COOLDOWN : BASE_COOLDOWN) * Math.pow(0.87, upgradeLevel(UpgradeType.REACTOR)); }
    public int getBulletLimit() { return (isActive(PowerUpType.TRIPLE) ? TRIPLE_BULLETS : isActive(PowerUpType.RAPID) ? RAPID_BULLETS : BASE_BULLETS) + upgradeLevel(UpgradeType.CARGADOR); }
    /** Velocidad de la nave en px/s (propulsores +10 % por nivel). */
    public double getSpeed() { return SPEED * (1 + 0.10 * upgradeLevel(UpgradeType.PROPULSORES)); }
    public boolean canFire() { return active && cooldown <= 0; }
    public void registerShot() { cooldown = getFireCooldown(); muzzle = 0.09; }

    // ------------------------------------------------------------ daño
    public boolean isInvulnerable() { return invulnerable > 0; }
    public double getInvulnerableTime() { return invulnerable; }

    /**
     * Aplica un impacto. Con escudo activo lo absorbe (consume una carga, salvo un breve periodo de gracia);
     * si no, pierde una vida y queda invulnerable unos segundos.
     */
    public HitResult takeHit() {
        if (!active || isDashing()) return HitResult.IGNORED;          // la esquiva evita el impacto sin gastar escudo
        if (hasShield()) {
            if (shieldGrace <= 0) {
                shieldGrace = 0.35;
                if (--shieldCharges <= 0) { timers.remove(PowerUpType.SHIELD); expired.add(PowerUpType.SHIELD); }
            }
            return HitResult.ABSORBED;
        }
        if (isInvulnerable()) return HitResult.IGNORED;
        lives = Math.max(0, lives - 1);
        invulnerable = INVULNERABLE_TIME + 0.75 * upgradeLevel(UpgradeType.CASCO);
        return HitResult.DAMAGED;
    }

    // ------------------------------------------------------------ mejoras entre oleadas
    public int upgradeLevel(UpgradeType t) { return upgrades.getOrDefault(t, 0); }
    public Map<UpgradeType, Integer> getUpgrades() { return java.util.Collections.unmodifiableMap(upgrades); }
    public boolean hasWaveBuff(UpgradeType t) { return waveBuffs.contains(t); }
    public java.util.Set<UpgradeType> getWaveBuffs() { return java.util.Collections.unmodifiableSet(waveBuffs); }
    public boolean canTake(UpgradeType t) { return t.isWaveOnly() || upgradeLevel(t) < t.getMaxStacks(); }
    /** Aplica una mejora: las de partida se acumulan (hasta su tope); las de oleada quedan activas hasta {@link #clearWaveBuffs()}. */
    public boolean applyUpgrade(UpgradeType t) {
        if (t.isWaveOnly()) { waveBuffs.add(t); return true; }
        if (upgradeLevel(t) >= t.getMaxStacks()) return false;
        upgrades.merge(t, 1, Integer::sum);
        if (t == UpgradeType.ARSENAL) addBomb();
        return true;
    }
    public void clearWaveBuffs() { waveBuffs.clear(); }
    /** Activa un poder temporal con una duración distinta de la estándar (mejoras de arranque). */
    public void activateFor(PowerUpType type, double seconds) { activate(type); timers.put(type, seconds); }

    // ------------------------------------------------------------ bombas (cargas limitadas)
    public int getBombs() { return bombs; }
    /** Añade una carga de bomba. @return false si ya tenía el máximo */
    public boolean addBomb() { if (bombs >= getMaxBombs()) return false; bombs++; return true; }
    public int getMaxBombs() { return GameConfig.MAX_BOMBS + upgradeLevel(UpgradeType.ARSENAL); }
    /** Gasta una carga. @return false si no quedaban */
    public boolean useBomb() { if (bombs <= 0) return false; bombs--; return true; }

    // ------------------------------------------------------------ disparo cargado
    /** Tiempo para cargar del todo (el capacitor lo reduce un 30 % por nivel). */
    public double getChargeTime() { return CHARGE_TIME * Math.pow(0.7, upgradeLevel(UpgradeType.CAPACITOR)); }
    public double getCharge() { return Math.min(1, charge / getChargeTime()); }
    public boolean isCharging() { return charge > 0; }
    /** Acumula carga mientras se mantiene la tecla. @return true justo en el instante en que llega al máximo */
    public boolean addCharge(double dt) {
        charge = Math.min(getChargeTime(), charge + dt);
        if (charge >= getChargeTime() && !chargeReady) { chargeReady = true; return true; }
        return false;
    }
    /** Suelta la carga: devuelve su nivel (0..1) y la reinicia. */
    public double releaseCharge() { double c = getCharge(); charge = 0; chargeReady = false; return c; }
    public void cancelCharge() { charge = 0; chargeReady = false; }
    public boolean canRelease() { return charge >= CHARGE_MIN * getChargeTime() / CHARGE_TIME; }

    // ------------------------------------------------------------ esquiva
    public boolean isDashing() { return dashTime > 0; }
    public double getDashCooldown() { return Math.max(0, dashCooldown); }
    public boolean canDash() { return active && isActive(PowerUpType.DASH) && dashCooldown <= 0 && dashTime <= 0; }
    public double getDashDirection() { return dashDir; }
    /** Impulso breve en la dirección de movimiento (o hacia donde miraba) con tiempo de recarga. */
    public boolean dash() {
        if (!canDash()) return false;
        dashDir = moveDir != 0 ? Math.signum(moveDir) : facing;
        dashTime = DASH_DURATION; dashCooldown = DASH_COOLDOWN;
        return true;
    }

    /** Escudo con duración y cargas propias (lo usa el escudo de equipo). */
    public void activateShield(double seconds, int charges) {
        timers.put(PowerUpType.SHIELD, seconds); shieldCharges = charges; shieldGrace = 0;
    }

    /** Pierde todas las vidas de golpe (los aliens llegaron al suelo). */
    public void kill() { lives = 0; active = false; cancelCharge(); }
    public void destroyShip() { active = false; cancelCharge(); }

    /** Añade una vida si no se alcanzó el máximo. @return true si se añadió */
    public boolean addLife() {
        if (lives >= GameConfig.MAX_LIVES) return false;
        lives++;
        return true;
    }

    /** Devuelve a la partida a una nave eliminada, con una vida e invulnerabilidad breve. */
    public void revive() {
        lives = 1; active = true; invulnerable = 2.5; timers.clear(); shieldCharges = 0; cancelCharge(); dashTime = 0;
    }

    // ------------------------------------------------------------ habilidades
    /** Activa (o renueva) una habilidad con duración. Los efectos no se acumulan: sólo se reinicia el tiempo. */
    public void activate(PowerUpType type) {
        if (!type.isTimed()) throw new IllegalArgumentException(type + " es instantáneo");
        // El disparo cargado es incompatible con rápido y triple: el último recogido reemplaza a los otros
        if (type == PowerUpType.CHARGE) { timers.remove(PowerUpType.RAPID); timers.remove(PowerUpType.TRIPLE); }
        if (type == PowerUpType.RAPID || type == PowerUpType.TRIPLE) { timers.remove(PowerUpType.CHARGE); cancelCharge(); }
        double extra = type == PowerUpType.SHIELD ? 4.0 * upgradeLevel(UpgradeType.ESCUDO_PLUS) : type == PowerUpType.CHARGE ? 10.0 * upgradeLevel(UpgradeType.CAPACITOR) : 0;
        timers.put(type, type.getDuration() + extra);
        if (type == PowerUpType.SHIELD) { shieldCharges = SHIELD_CHARGES; shieldGrace = 0; }
    }

    public boolean isActive(PowerUpType type) { return timers.containsKey(type); }
    public double getRemaining(PowerUpType type) { return timers.getOrDefault(type, 0.0); }
    public boolean hasShield() { return shieldCharges > 0 && timers.containsKey(PowerUpType.SHIELD); }
    public int getShieldCharges() { return shieldCharges; }

    /** Habilidades que terminaron desde la última llamada (para avisar con sonido/efecto). */
    public List<PowerUpType> drainExpired() {
        if (expired.isEmpty()) return List.of();
        List<PowerUpType> copy = new ArrayList<>(expired);
        expired.clear();
        return copy;
    }
}

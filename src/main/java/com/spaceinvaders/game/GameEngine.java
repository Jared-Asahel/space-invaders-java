package com.spaceinvaders.game;

import com.spaceinvaders.config.Difficulty;
import com.spaceinvaders.config.GameConfig;
import com.spaceinvaders.entities.*;
import com.spaceinvaders.exceptions.InvalidGameConfigurationException;
import com.spaceinvaders.managers.CollisionManager;
import com.spaceinvaders.managers.EffectsManager;
import com.spaceinvaders.managers.LevelManager;

import java.util.*;

/**
 * Motor de la partida: contiene TODA la lógica (sin Swing). Admite uno o dos jugadores en cooperativo
 * (puntuación, oleadas y objetivos compartidos; vidas y habilidades independientes). La GUI sólo llama a
 * {@link #update(double)}, lee el estado para dibujarlo y recibe avisos mediante {@link GameEventListener}.
 * Usa un paso fijo interno de 1/120 s para que las colisiones sean estables a cualquier FPS.
 *
 * <h3>Campaña</h3>
 * La partida es una campaña por sectores. Cada sector tiene {@value GameConfig#WAVES_PER_SECTOR} oleadas normales y
 * termina con un jefe (el nivel nº 6 del sector). La barra de progreso ({@link #getCampaignProgress()}) sube al
 * eliminar enemigos y al completar oleadas; al llegar al 100 % (oleada final despejada, sin enemigos activos) se
 * muestra «JEFE INMINENTE», entra el jefe y comienza la pelea. Al vencerlo hay pantalla de victoria con la
 * puntuación del sector y la recompensa, y el jugador decide cuándo continuar con {@link #continueCampaign()}.
 * <pre>
 * READY → PLAYING → LEVEL_CLEAR → … (5 oleadas) → BOSS_WARNING → BOSS_INTRO → BOSS_FIGHT → BOSS_DEFEAT → SECTOR_CLEAR → READY (sector+1)
 * </pre>
 *
 * <h3>Poderes</h3>
 * Las cápsulas que sueltan los enemigos dan: escudo, disparo rápido, triple, <b>disparo cargado</b> (mantener y soltar,
 * atraviesa enemigos), <b>esquiva</b> (impulso con recarga), <b>bomba</b> (cargas almacenadas, máx. 3, se usa con tecla),
 * <b>reparación</b> (+1 vida, máx. 2 por sector) y <b>escudo de equipo</b> (solo cooperativo). Los poderes avanzados
 * empiezan a caer desde el sector 2 y la frecuencia sube con la dificultad y el sector.
 */
public class GameEngine implements CollisionManager.Handler {
    public enum Phase { READY, PLAYING, LEVEL_CLEAR, UPGRADE_CHOICE, BOSS_WARNING, BOSS_INTRO, BOSS_FIGHT, BOSS_DEFEAT, SECTOR_CLEAR, DYING, GAME_OVER }

    private static final double STEP = 1.0 / 120.0;
    private static final double BOMB_RADIUS = 95;
    private static final double DROP_CHANCE = 0.07, DROP_CHANCE_ARMORED = 0.14;
    private static final int DROP_PITY = 16;
    /** Tiempo mínimo que se muestra la pantalla de victoria antes de aceptar «continuar» (evita saltarla sin querer). */
    public static final double SECTOR_CLEAR_MIN = 1.2;
    private static final double WARNING_TIME = 3.2, DEFEAT_TIME = 3.4, WAVE_SUMMARY_TIME = 2.8;

    private final Difficulty difficulty;
    private final int highScoreAtStart;
    private final int startSector;
    private final Random rng;
    private final EffectsManager effects;
    private final CollisionManager collisions = new CollisionManager();
    private final List<Player> players = new ArrayList<>();
    private final InputState[] inputs;
    private final boolean[] prevBomb, prevDash;
    private final List<Projectile> bullets = new ArrayList<>();
    private final List<Shield> shields = new ArrayList<>();
    private final List<PowerUp> pickups = new ArrayList<>();
    private final List<Drone> drones = new ArrayList<>();
    private final List<BossBeam> beams = new ArrayList<>();
    private final List<Hazard> hazards = new ArrayList<>();
    private WaveObjective objective;
    private double hazardTimer;
    // mejoras entre oleadas
    private final List<UpgradeType> upgradeOffer = new ArrayList<>();
    private final int[] upgradeCursor = new int[2];
    private final UpgradeType[] upgradeChoice = new UpgradeType[2];
    private final boolean[] upgradeDone = new boolean[2];
    private double upgradeTimer;
    // evaluación de sector
    private int sectorShots, sectorHits, livesLostSector, objectivesDone, objectivesTotal, sectorFirstLives;
    private double sectorTime;
    private SectorEvaluation lastEvaluation;
    private boolean endless, campaignComplete;
    private Set<Medal> knownMedals = EnumSet.noneOf(Medal.class);
    private Map<Integer, String> knownRanks = new HashMap<>();
    private final List<PowerUpType> wavePowerUps = new ArrayList<>();
    private GameEventListener listener = new GameEventListener() {
        @Override public void onEvent(GameEvent e) { }
        @Override public void onGameOver(GameResult r) { }
    };

    private AlienFormation formation;
    private LevelConfig cfg;
    private Ufo ufo;
    private Boss boss;
    private Phase phase = Phase.READY;
    private int score, sector, stage, killsSinceDrop, sectorKills, wavesDone, waveKills, waveStartScore, sectorStartScore, lifeDrops;
    private int bossesDefeated;
    private double phaseTimer, fireTimer, ufoTimer, accumulator, sparkTimer, bossShotTimer, bossHitTimer, defeatFx, weakTextTimer;
    private WaveSummary lastSummary;
    private SectorReport sectorReport;
    private boolean pendingCoreReward;

    public GameEngine(Difficulty difficulty, int highScore, Random rng) { this(difficulty, highScore, rng, 1); }

    public GameEngine(Difficulty difficulty, int highScore, Random rng, int playerCount) { this(difficulty, highScore, rng, playerCount, 1); }

    /**
     * @param playerCount 1 (individual) ó 2 (cooperativo local)
     * @param startSector sector inicial (1 en una campaña normal; mayor sirve para pruebas y para practicar jefes)
     * @throws InvalidGameConfigurationException número de jugadores o sector inválidos
     */
    public GameEngine(Difficulty difficulty, int highScore, Random rng, int playerCount, int startSector) {
        if (playerCount < 1 || playerCount > 2) throw new InvalidGameConfigurationException("Número de jugadores inválido: " + playerCount);
        if (startSector < 1 || startSector > 99) throw new InvalidGameConfigurationException("Sector inicial inválido: " + startSector);
        this.difficulty = difficulty;
        this.highScoreAtStart = highScore;
        this.startSector = startSector;
        this.rng = rng;
        this.effects = new EffectsManager(rng);
        this.inputs = new InputState[playerCount];
        this.prevBomb = new boolean[playerCount];
        this.prevDash = new boolean[playerCount];
        for (int i = 0; i < playerCount; i++) inputs[i] = new InputState();
        startNewGame();
    }

    public void setListener(GameEventListener l) { this.listener = l; }

    // ----------------------------------------------------------------- ciclo de vida
    /** Reinicia TODO el estado de la partida (campaña, jefe, drones, láseres, poderes y efectos). */
    public final void startNewGame() {
        score = 0; sector = startSector; stage = 1; killsSinceDrop = 0; bossesDefeated = 0;
        players.clear();
        for (int i = 0; i < inputs.length; i++) players.add(new Player(i, difficulty.getLives()));
        effects.clear();
        for (InputState in : inputs) in.reset();
        Arrays.fill(prevBomb, false); Arrays.fill(prevDash, false);
        boss = null; drones.clear(); beams.clear(); hazards.clear(); lastSummary = null; sectorReport = null; pendingCoreReward = false;
        lastEvaluation = null; endless = LevelManager.isEndless(sector); campaignComplete = false;
        upgradeOffer.clear(); Arrays.fill(upgradeChoice, null); Arrays.fill(upgradeDone, false); Arrays.fill(upgradeCursor, 0);
        beginSector();
        buildLevel();
    }

    private void beginSector() {
        sectorKills = 0; wavesDone = 0; lifeDrops = 0; sectorStartScore = score;
        sectorShots = sectorHits = livesLostSector = objectivesDone = objectivesTotal = 0; sectorTime = 0;
        sectorFirstLives = 0;
        for (Player p : players) sectorFirstLives += Math.max(0, p.getLives());
        endless = LevelManager.isEndless(sector);
    }

    private void buildLevel() {
        cfg = LevelManager.forWave(sector, stage);
        formation = new AlienFormation(cfg, difficulty, LevelManager.waveIndex(sector, stage));
        rebuildShields();
        bullets.clear(); pickups.clear(); drones.clear(); beams.clear(); wavePowerUps.clear();
        boss = null;
        ufo = null;
        ufoTimer = nextUfoDelay();
        fireTimer = 1.6;
        waveKills = 0; waveStartScore = score;
        hazards.clear();
        objective = new WaveObjective(LevelManager.objectiveFor(sector, stage), sector);
        hazardTimer = nextHazardDelay();
        applyWaveBuffs(true);
        placePlayers();
        phase = Phase.READY;
        phaseTimer = 2.2;
    }

    private double nextHazardDelay() {
        double base = Math.max(6.0, 16.0 - 1.5 * Math.max(0, sector - 2));
        if (objective != null && objective.getType() == ObjectiveType.SURVIVE) base *= 0.6;
        return base * (0.7 + 0.6 * rng.nextDouble());
    }

    private void rebuildShields() {
        shields.clear();
        double gap = GameConfig.WIDTH / (double) GameConfig.SHIELD_COUNT;
        for (int i = 0; i < GameConfig.SHIELD_COUNT; i++) {
            shields.add(new Shield(gap * (i + 0.5) - Shield.COLS * Shield.CELL / 2.0, GameConfig.SHIELD_Y));
        }
    }

    private void placePlayers() {
        for (Player p : players) {
            if (players.size() == 1) p.center();
            else p.setX(GameConfig.WIDTH * (p.getIndex() == 0 ? 0.33 : 0.67) - p.getWidth() / 2.0);
        }
    }

    // ----------------------------------------------------------------- actualización
    /** Avanza la simulación {@code dt} segundos (se subdivide en pasos fijos). */
    public void update(double dt) {
        accumulator += Math.min(dt, 0.1);
        while (accumulator >= STEP) { step(STEP); accumulator -= STEP; }
    }

    private void step(double dt) {
        effects.update(dt);
        sparkTimer -= dt;
        if (bossShotTimer > 0) bossShotTimer -= dt;
        if (bossHitTimer > 0) bossHitTimer -= dt;
        if (weakTextTimer > 0) weakTextTimer -= dt;
        for (Player p : players) {
            if (!p.isActive() || phase == Phase.GAME_OVER) continue;
            p.setMoveDirection(inputs[p.getIndex()].direction());
            p.update(dt);
            for (PowerUpType t : p.drainExpired()) {
                listener.onEvent(GameEvent.POWERUP_EXPIRED);
                effects.floatingText(t.getLabel() + " ✕", p.getCenterX(), p.getY() - 8, 0x8A93C9, 12f);
            }
            if (p.getMoveDirection() != 0 && sparkTimer <= 0) {            // estela de los motores al moverse
                effects.spark(p.getCenterX() - p.getMoveDirection() * 8 + rng.nextInt(7) - 3, p.getY() + p.getHeight() + 2,
                        -p.getMoveDirection() * (20 + rng.nextInt(40)), 40 + rng.nextInt(40), 0.3, p.getIndex() == 0 ? 0x2BD9FF : 0xFF4FD8, 3f);
            }
            if (p.isDashing() && sparkTimer <= 0) {
                effects.spark(p.getCenterX() - p.getDashDirection() * 14, p.getY() + 12, -p.getDashDirection() * 60, 0, 0.35, 0x9B5CFF, 4f);
            }
        }
        if (sparkTimer <= 0) sparkTimer = 0.035;
        boolean canAct = phase == Phase.PLAYING || phase == Phase.BOSS_FIGHT;
        if (canAct || phase == Phase.BOSS_INTRO) sectorTime += dt;
        abilities(dt, canAct);
        switch (phase) {
            case READY -> { phaseTimer -= dt; if (phaseTimer <= 0) phase = Phase.PLAYING; }
            case PLAYING -> stepPlaying(dt);
            case LEVEL_CLEAR -> { phaseTimer -= dt; if (phaseTimer <= 0) afterWaveSummary(); }
            case UPGRADE_CHOICE -> stepUpgradeChoice(dt);
            case BOSS_WARNING -> {
                phaseTimer -= dt;
                if (((int) (phaseTimer * 3)) != ((int) ((phaseTimer + dt) * 3))) effects.flash(0.18, 0xFF1A3C);   // luces de alarma
                if (phaseTimer <= 0) beginBossIntro();
            }
            case BOSS_INTRO -> {
                phaseTimer -= dt;
                boss.update(dt, null);
                effects.shake(0.08, 2 + 3 * (1 - boss.getEnterProgress()));
                if (!boss.isEntering()) { phase = Phase.BOSS_FIGHT; effects.shake(0.5, 8); applyWaveBuffs(false); }
            }
            case BOSS_FIGHT -> stepBoss(dt);
            case BOSS_DEFEAT -> stepBossDefeat(dt);
            case SECTOR_CLEAR -> phaseTimer += dt;           // tiempo transcurrido en la pantalla de victoria
            case DYING -> {
                phaseTimer -= dt;
                if (phaseTimer <= 0) {
                    phase = Phase.GAME_OVER;
                    listener.onEvent(GameEvent.GAME_OVER);
                    int[] each = new int[players.size()];
                    for (Player p : players) each[p.getIndex()] = p.getScore();
                    listener.onGameOver(new GameResult(score, getLevel(), score > 0 && score > highScoreAtStart, players.size(), each, sector));
                }
            }
            case GAME_OVER -> { }
        }
    }

    private void stepPlaying(double dt) {
        fireAll();
        formation.update(dt);
        for (Shield s : shields) for (Alien a : formation.getAliens()) s.crush(a.getBounds());   // aliens aplastan escudos
        if (formation.lowestBottom() >= GameConfig.PLAYER_Y) { invasion(); return; }

        enemyFire(dt);
        updateUfo(dt);
        objective.update(dt);
        stepHazards(dt);
        for (Projectile b : bullets) b.update(dt);
        for (PowerUp pu : pickups) pu.update(dt);
        collisions.process(bullets, formation.getAliens(), ufo, players, shields, this);
        if (phase == Phase.PLAYING) collisions.processObjectives(bullets, objective.getSatellite(), objective.getGenerators(), hazards, players, this);
        if (phase == Phase.PLAYING) collisions.processPickups(pickups, players, this);
        if (phase == Phase.PLAYING) checkObjective();

        bullets.removeIf(b -> !b.isActive());
        pickups.removeIf(pu -> !pu.isActive());
        hazards.removeIf(h -> !h.isActive());
        formation.removeDead();
        shields.removeIf(Shield::isDestroyed);
        if (phase == Phase.PLAYING && waveFinished()) levelCleared();
    }

    /** La oleada termina al despejar a la flota; en «generadores» además deben estar destruidos (si no, la oleada sigue aunque no queden aliens). */
    private boolean waveFinished() {
        if (!formation.isEmpty()) return false;
        return objective.getType() != ObjectiveType.GENERATORS || objective.allGeneratorsDown();
    }

    // ----------------------------------------------------------------- objetivos alternativos y peligros
    /** Comprueba si el objetivo especial de la oleada ya se cumplió y, si es así, retira a la flota restante. */
    private void checkObjective() {
        if (objective.getType() == ObjectiveType.SURVIVE && objective.timeUp() && !formation.isEmpty()) {
            for (Alien a : formation.getAliens()) { effects.explosion(a.getCenterX(), a.getCenterY(), 0x8A93C9, 8); a.deactivate(); }   // llega el refuerzo: la flota se retira
            effects.flash(0.3, 0x39FF88);
            effects.floatingText("¡LLEGÓ EL REFUERZO!", GameConfig.WIDTH / 2.0, 300, 0x39FF88, 22f);
        } else if (objective.allGeneratorsDown() && !formation.isEmpty()) {
            overload();
        }
    }

    /** Sobrecarga: al caer el último generador explota la flota entera (puntos reducidos a la mitad). */
    private void overload() {
        for (Alien a : formation.getAliens()) {
            if (!a.isActive()) continue;
            award(null, a.getPoints() / 2);
            sectorKills++; waveKills++;
            effects.explosion(a.getCenterX(), a.getCenterY(), 0xFFB02E, 14);
            a.deactivate();
        }
        effects.shake(0.9, 9); effects.flash(0.4, 0xFFFFFF);
        effects.floatingText("¡SOBRECARGA!", GameConfig.WIDTH / 2.0, 300, 0xFFB02E, 26f);
        listener.onEvent(GameEvent.BOMB_EXPLODED);
    }

    private void stepHazards(double dt) {
        if (sector >= 2) {                                     // los meteoros llegan a partir del sector 2
            hazardTimer -= dt;
            if (hazardTimer <= 0) {
                hazardTimer = nextHazardDelay();
                int active = 0;
                for (Hazard h : hazards) if (h.isActive()) active++;
                if (active < 2) {
                    double hx = 60 + rng.nextDouble() * (GameConfig.WIDTH - 120);
                    hazards.add(new Hazard(hx));
                    listener.onEvent(GameEvent.HAZARD_WARNING);
                }
            }
        }
        for (Hazard h : hazards) {
            h.update(dt);
            if (h.isActive() && !h.isWarning()) for (Shield s : shields) s.crush(h.getBounds());
        }
    }

    // ----------------------------------------------------------------- mejoras entre oleadas
    private List<Player> chooserPlayers() { return alivePlayers(); }

    /** Prepara las tres tarjetas: variadas, solo mejoras que el jugador aún puede recibir, y al menos una de cada tipo si es posible. */
    private void beginUpgradeChoice() {
        upgradeOffer.clear();
        List<UpgradeType> pool = new ArrayList<>();
        for (UpgradeType t : UpgradeType.values()) {
            if (t == UpgradeType.ENEMIGOS_LENTOS && stage >= GameConfig.WAVES_PER_SECTOR) continue;      // la próxima etapa es el jefe: no hay flota que ralentizar
            boolean anyCan = false;
            for (Player p : chooserPlayers()) if (p.canTake(t)) anyCan = true;
            if (anyCan) pool.add(t);
        }
        Collections.shuffle(pool, rng);
        List<UpgradeType> run = new ArrayList<>(), wave = new ArrayList<>();
        for (UpgradeType t : pool) (t.isWaveOnly() ? wave : run).add(t);
        if (!run.isEmpty()) upgradeOffer.add(run.remove(0));
        if (!wave.isEmpty()) upgradeOffer.add(wave.remove(0));
        List<UpgradeType> rest = new ArrayList<>(run); rest.addAll(wave); Collections.shuffle(rest, rng);
        while (upgradeOffer.size() < 3 && !rest.isEmpty()) upgradeOffer.add(rest.remove(0));
        Collections.shuffle(upgradeOffer, rng);
        Arrays.fill(upgradeChoice, null); Arrays.fill(upgradeDone, false); Arrays.fill(upgradeCursor, 0);
        for (Player p : players) if (!p.isActive()) upgradeDone[p.getIndex()] = true;             // un jugador eliminado no elige
        upgradeTimer = 25;
        phase = Phase.UPGRADE_CHOICE;
        listener.onEvent(GameEvent.UPGRADE_OFFERED);
        if (upgradeOffer.isEmpty() || allUpgradesDone()) finishUpgradeChoice();
    }

    private boolean allUpgradesDone() {
        for (int i = 0; i < players.size(); i++) if (!upgradeDone[i]) return false;
        return true;
    }

    private void stepUpgradeChoice(double dt) {
        upgradeTimer -= dt;
        if (upgradeTimer <= 0) {                                    // tiempo agotado: se confirma la tarjeta marcada
            for (int i = 0; i < players.size(); i++) if (!upgradeDone[i]) confirmUpgrade(i);
        }
    }

    public List<UpgradeType> getUpgradeOffer() { return Collections.unmodifiableList(upgradeOffer); }
    public int getUpgradeCursor(int player) { return upgradeCursor[player]; }
    public UpgradeType getUpgradeChoice(int player) { return upgradeChoice[player]; }
    public boolean isUpgradeDone(int player) { return upgradeDone[player]; }
    public double getUpgradeTimer() { return Math.max(0, upgradeTimer); }

    /** Mueve el cursor de la tarjeta de un jugador (-1 izquierda, +1 derecha). */
    public void moveUpgradeCursor(int player, int delta) {
        if (phase != Phase.UPGRADE_CHOICE || upgradeDone[player] || upgradeOffer.isEmpty()) return;
        upgradeCursor[player] = Math.floorMod(upgradeCursor[player] + delta, upgradeOffer.size());
    }

    /** Elige la tarjeta {@code index} y la confirma. @return false si no se pudo */
    public boolean selectUpgrade(int player, int index) {
        if (phase != Phase.UPGRADE_CHOICE || player < 0 || player >= players.size() || upgradeDone[player] || index < 0 || index >= upgradeOffer.size()) return false;
        upgradeCursor[player] = index;
        return confirmUpgrade(player);
    }

    /** Confirma la tarjeta marcada por el cursor del jugador. */
    public boolean confirmUpgrade(int player) {
        if (phase != Phase.UPGRADE_CHOICE || upgradeDone[player] || upgradeOffer.isEmpty()) return false;
        UpgradeType t = upgradeOffer.get(upgradeCursor[player]);
        Player p = players.get(player);
        upgradeChoice[player] = t;
        upgradeDone[player] = true;
        if (!p.applyUpgrade(t)) upgradeChoice[player] = null;      // ya lo tenía al máximo (no debería ocurrir): sin efecto
        else effects.floatingText(t.getLabel(), p.getCenterX(), p.getY() - 10, t.getRgb(), 14f);
        listener.onEvent(GameEvent.UPGRADE_CHOSEN);
        if (allUpgradesDone()) finishUpgradeChoice();
        return true;
    }

    private void finishUpgradeChoice() {
        if (stage < GameConfig.WAVES_PER_SECTOR) { stage++; buildLevel(); }
        else beginBossWarning();
    }

    /** Efectos de las mejoras «de la próxima oleada» al empezarla (o al empezar el jefe). */
    private void applyWaveBuffs(boolean newWave) {
        boolean slow = false;
        for (Player p : players) {
            if (!p.isActive()) continue;
            if (p.hasWaveBuff(UpgradeType.ESCUDO_ARRANQUE)) p.activate(PowerUpType.SHIELD);
            if (p.hasWaveBuff(UpgradeType.CARGA_ARRANQUE)) p.activateFor(PowerUpType.CHARGE, 25);
            if (p.hasWaveBuff(UpgradeType.ESQUIVA_ARRANQUE)) p.activateFor(PowerUpType.DASH, 30);
            if (p.hasWaveBuff(UpgradeType.ENEMIGOS_LENTOS)) slow = true;
        }
        if (newWave && slow && formation != null) formation.setSpeedScale(0.75);
    }

    private void fireAll() {
        for (Player p : players) {
            InputState in = inputs[p.getIndex()];
            boolean charging = p.isActive(PowerUpType.CHARGE) && in.charge;      // mientras se carga no se dispara normal
            if (p.isActive() && in.fire && !charging) tryFire(p);
        }
    }

    private int countBullets(Projectile.Owner o, int ownerId) {
        int n = 0;
        for (Projectile b : bullets) if (b.isActive() && b.getOwner() == o && (ownerId < 0 || b.getOwnerId() == ownerId)) n++;
        return n;
    }

    // ----------------------------------------------------------------- disparo del jugador
    private void tryFire(Player p) {
        if (!p.canFire() || countBullets(Projectile.Owner.PLAYER, p.getIndex()) >= p.getBulletLimit()) return;
        double bx = p.getCenterX() - 3, by = p.getY() - 12;
        bullets.add(new Projectile(bx, by, 0, -520, Projectile.Owner.PLAYER, p.getIndex()));
        if (p.isActive(PowerUpType.TRIPLE)) {            // disparo triple: abanico de tres proyectiles
            bullets.add(new Projectile(bx - 10, by + 6, -130, -505, Projectile.Owner.PLAYER, p.getIndex()));
            bullets.add(new Projectile(bx + 10, by + 6, 130, -505, Projectile.Owner.PLAYER, p.getIndex()));
        }
        sectorShots += p.isActive(PowerUpType.TRIPLE) ? 3 : 1;
        p.registerShot();
        listener.onEvent(p.getIndex() == 0 ? GameEvent.PLAYER_SHOT : GameEvent.PLAYER2_SHOT);
    }

    // ----------------------------------------------------------------- habilidades con tecla (carga, esquiva, bomba)
    private void abilities(double dt, boolean canAct) {
        for (Player p : players) {
            int i = p.getIndex();
            InputState in = inputs[i];
            boolean bombPressed = in.bomb && !prevBomb[i], dashPressed = in.dash && !prevDash[i];
            prevBomb[i] = in.bomb; prevDash[i] = in.dash;
            if (!p.isActive()) continue;
            if (!canAct || !p.isActive(PowerUpType.CHARGE)) { if (p.isCharging()) p.cancelCharge(); }
            else if (in.charge) {
                if (p.addCharge(dt)) {
                    listener.onEvent(GameEvent.CHARGE_READY);
                    effects.ring(p.getCenterX(), p.getY() - 6, 0x4DE1FF, 34, 0.35, 3f);
                }
            } else if (p.isCharging()) {
                if (p.canRelease()) fireCharged(p, p.releaseCharge()); else p.cancelCharge();
            }
            if (!canAct) continue;
            if (dashPressed && p.dash()) {
                listener.onEvent(GameEvent.DASH_USED);
                effects.ring(p.getCenterX(), p.getY() + 14, 0x9B5CFF, 36, 0.3, 3f);
                effects.floatingText("ESQUIVA", p.getCenterX(), p.getY() - 10, 0x9B5CFF, 12f);
            }
            if (bombPressed) useBomb(p);
        }
    }

    /** Disparo cargado: más carga = más ancho, atraviesa más objetivos y hace más daño a un jefe. */
    private void fireCharged(Player p, double c) {
        int pierce = 3 + (int) Math.round(c * 3), damage = 3 + (int) Math.round(c * 5), w = 14 + (int) (c * 14);
        bullets.add(new Projectile(p.getCenterX() - w / 2.0, p.getY() - 34, 0, -640, p.getIndex(), w, 40, pierce, damage, c));
        sectorShots++;
        p.registerShot();
        effects.ring(p.getCenterX(), p.getY() - 8, 0x4DE1FF, 30 + 20 * c, 0.3, 4f);
        listener.onEvent(GameEvent.CHARGED_SHOT);
    }

    // ----------------------------------------------------------------- disparos enemigos
    private List<Player> alivePlayers() {
        List<Player> l = new ArrayList<>(2);
        for (Player p : players) if (p.isActive()) l.add(p);
        return l;
    }

    private int waveIdx() { return LevelManager.waveIndex(sector, Math.min(stage, GameConfig.WAVES_PER_SECTOR)); }

    private void enemyFire(double dt) {
        fireTimer -= dt;
        if (fireTimer > 0) return;
        double ratio = formation.alive() / (double) Math.max(1, formation.total());
        double coop = players.size() == 2 ? 0.85 : 1.0;            // en cooperativo los enemigos disparan algo más
        fireTimer = cfg.fireInterval() * difficulty.getFireIntervalMultiplier() * coop * (0.6 + 0.8 * rng.nextDouble()) * (0.55 + 0.45 * ratio);
        List<Player> alive = alivePlayers();
        int maxBullets = cfg.maxEnemyBullets() + (players.size() == 2 ? 1 : 0);
        if (alive.isEmpty() || countBullets(Projectile.Owner.ENEMY, -1) >= maxBullets) return;
        Player target = alive.get(rng.nextInt(alive.size()));
        Alien shooter = chooseShooter(target);
        if (shooter == null) return;
        // El disparo se dirige hacia la zona donde está el jugador elegido (velocidad lateral limitada)
        int level = waveIdx();
        double speed = Math.min(380, 250 + 12 * level);
        double sx = shooter.getCenterX(), sy = shooter.getY() + shooter.getHeight();
        double tx = target.getCenterX(), ty = target.getY();
        Satellite sat = objective != null ? objective.getSatellite() : null;
        if (sat != null && sat.isActive() && rng.nextDouble() < 0.45) { tx = sat.getCenterX(); ty = sat.getY(); }   // objetivo «proteger el satélite»
        double flight = Math.max(0.2, (ty - sy) / speed);
        double maxVx = Math.min(130, 70 + 10 * level);
        double vx = Math.max(-maxVx, Math.min(maxVx, (tx - sx) / flight * 0.8));
        bullets.add(new Projectile(sx - 3, sy, vx, speed, Projectile.Owner.ENEMY, -1));
        listener.onEvent(GameEvent.ENEMY_SHOT);
    }

    /** Elige al tirador entre la línea frontal, favoreciendo las columnas cercanas al objetivo (ruleta ponderada). */
    private Alien chooseShooter(Player target) {
        List<Alien> front = formation.frontLine();
        if (front.isEmpty()) return null;
        double[] w = new double[front.size()];
        double sum = 0;
        for (int i = 0; i < w.length; i++) {
            double d = Math.abs(front.get(i).getCenterX() - target.getCenterX()) / 110.0;
            w[i] = 0.12 + 1.0 / (1 + d * d);          // más probabilidad cuanto más cerca está del jugador
            sum += w[i];
        }
        double pick = rng.nextDouble() * sum;
        for (int i = 0; i < w.length; i++) { pick -= w[i]; if (pick <= 0) return front.get(i); }
        return front.get(front.size() - 1);
    }

    // ----------------------------------------------------------------- OVNI
    private double nextUfoDelay() { return cfg.ufoMinDelay() + rng.nextDouble() * (cfg.ufoMaxDelay() - cfg.ufoMinDelay()); }

    private void updateUfo(double dt) {
        if (ufo == null) {
            ufoTimer -= dt;
            if (ufoTimer <= 0) {
                ufo = new Ufo(rng.nextBoolean(), rng.nextInt(4), 120 + 10 * Math.min(waveIdx(), 6));
                listener.onEvent(GameEvent.UFO_APPEARED);
            }
        } else {
            ufo.update(dt);
            if (!ufo.isActive()) { ufo = null; ufoTimer = nextUfoDelay(); listener.onEvent(GameEvent.UFO_LEFT); }
        }
    }

    // ----------------------------------------------------------------- eventos de colisión
    private Player owner(Projectile by) {
        if (by == null || by.getOwnerId() < 0 || by.getOwnerId() >= players.size()) return null;
        return players.get(by.getOwnerId());
    }

    /** Suma puntos aplicando las mejoras de puntuación del jugador (chatarrero, puntos dobles). @return los puntos realmente sumados */
    private int award(Player p, int points) {
        if (p != null) {
            double m = (1 + 0.25 * p.upgradeLevel(UpgradeType.CHATARRERO)) * (p.hasWaveBuff(UpgradeType.PUNTOS_DOBLES) ? 2 : 1);
            points = (int) Math.round(points * m);
        } else {
            boolean dbl = false;
            for (Player q : players) if (q.hasWaveBuff(UpgradeType.PUNTOS_DOBLES)) dbl = true;
            if (dbl) points *= 2;
        }
        score += points;
        if (p != null) p.addScore(points);
        return points;
    }

    /** Cuenta un acierto para la precisión del sector (una sola vez por disparo). */
    private void landed(Projectile by) {
        if (by != null && by.getOwner() == Projectile.Owner.PLAYER && by.markLanded()) sectorHits++;
    }

    @Override public void onAlienHit(Alien a, boolean destroyed, Projectile by) {
        Player shooter = owner(by);
        landed(by);
        scoreAlien(a, destroyed, shooter, true);
        if (destroyed) {
            killsSinceDrop++;
            double chance = a.getType() == AlienType.ARMORED ? DROP_CHANCE_ARMORED : DROP_CHANCE;
            int luck = 0;
            for (Player q : players) luck = Math.max(luck, q.upgradeLevel(UpgradeType.SUERTE));
            chance *= difficulty.getDropMultiplier() * Math.min(1.4, 1 + 0.08 * (sector - 1)) * (1 + 0.35 * luck);   // más ayuda en difícil, en sectores avanzados y con «suerte»
            if (killsSinceDrop >= DROP_PITY || rng.nextDouble() < chance) dropPickup(a.getCenterX(), a.getY() + a.getHeight() / 2.0, false);
        }
    }

    private void scoreAlien(Alien a, boolean destroyed, Player credit, boolean sound) {
        double cx = a.getCenterX(), cy = a.getY() + a.getHeight() / 2.0;
        if (destroyed) {
            int got = award(credit, a.getPoints());
            if (credit != null) credit.addKill();
            sectorKills++; waveKills++;
            effects.explosion(cx, cy, colorOf(a.getType()), 18);
            effects.floatingText("+" + got, cx, cy, 0xFFFFFF);
            if (sound) listener.onEvent(GameEvent.ALIEN_DESTROYED);
        } else {
            effects.explosion(cx, cy, 0xFFFFFF, 6);
            if (sound) listener.onEvent(GameEvent.ALIEN_DAMAGED);
        }
    }

    @Override public void onUfoDestroyed(Ufo u, Projectile by) {
        landed(by);
        award(owner(by), u.getPoints());
        effects.explosion(u.getCenterX(), u.getY() + 10, 0xFF4F6D, 34);
        effects.floatingText("+" + u.getPoints(), u.getCenterX(), u.getY(), 0xFFE08A, 20f);
        dropPickup(u.getCenterX(), u.getY() + 10, true);            // el OVNI siempre suelta un bonus
        ufo = null;
        ufoTimer = nextUfoDelay();
        listener.onEvent(GameEvent.UFO_DESTROYED);
    }

    @Override public void onPlayerHit(Player p, Projectile by) { damagePlayer(p); }

    @Override public void onShieldHit(Shield s, Projectile p) {
        effects.explosion(p.getX() + p.getWidth() / 2.0, p.getY() + (p.isMovingUp() ? 0 : p.getHeight()), 0x39FF88, 5);
    }

    @Override public void onBulletsClash(Projectile a, Projectile b) {
        effects.explosion(a.getX(), a.getY(), 0xFFFFFF, 8);
    }

    @Override public void onBossHit(Boss b, Projectile by, Boss.Hit hit) {
        double px = by.getX() + by.getWidth() / 2.0, py = by.getY();
        if (hit.applied()) {
            landed(by);
            int d = Math.max(1, hit.damage());
            award(owner(by), 10 * d);
            effects.explosion(px, py, b.getType().getRgb(), 6 + 2 * Math.min(4, d));
            if (bossHitTimer <= 0) { listener.onEvent(GameEvent.BOSS_HIT); bossHitTimer = 0.09; }
            boolean weak = hit.zone().equals("HANGAR") || hit.zone().equals("NÚCLEO");
            if (weak && weakTextTimer <= 0) {
                effects.floatingText("¡PUNTO DÉBIL!", px, py - 14, 0xFFE14D, 15f);
                weakTextTimer = 0.6;
            }
            if (hit.sync()) {                                           // cooperativo: dos impactos casi a la vez
                effects.floatingText("¡SINCRONIZADO! ×2", px, py - 30, 0x39FF88, 16f);
                effects.ring(px, py, 0x39FF88, 40, 0.3, 3f);
                listener.onEvent(GameEvent.SYNC_HIT);
            }
        } else {                                                        // protegido: chispa azul y sonido de rebote
            effects.explosion(px, py, 0x4DE1FF, 4);
            if (bossHitTimer <= 0) { listener.onEvent(GameEvent.BOSS_SHIELD); bossHitTimer = 0.12; }
        }
    }

    /** Efectos y puntos por los componentes que el jefe perdió desde la última comprobación. */
    private void handleDestroyedParts() {
        for (BossPart p : boss.drainDestroyed()) {
            java.awt.geom.Rectangle2D r = p.bounds(boss);
            String name = switch (p.getKind()) { case TURRET_L -> "TORRETA IZQ."; case TURRET_R -> "TORRETA DER."; default -> "PILAR"; };
            effects.explosion(r.getCenterX(), r.getCenterY(), 0xFFB02E, 26);
            effects.floatingText(name + " DESTRUIDA", r.getCenterX(), r.getCenterY(), 0xFFE14D, 16f);
            effects.shake(0.3, 5);
            for (Player q : players) if (q.isActive()) award(q, 300 / players.size());
            listener.onEvent(GameEvent.PART_DESTROYED);
        }
    }

    @Override public void onSatelliteHit(Satellite s, Projectile by) {
        double cx = s.getCenterX(), cy = s.getCenterY();
        boolean dead = s.hit();
        effects.explosion(cx, cy, dead ? 0xFFB02E : 0xFFFFFF, dead ? 30 : 8);
        if (dead) {
            objective.markSatelliteLost();
            effects.shake(0.5, 6);
            effects.floatingText("¡SATÉLITE PERDIDO!", GameConfig.WIDTH / 2.0, 300, 0xFF5C7A, 22f);
            listener.onEvent(GameEvent.OBJECTIVE_FAILED);
        } else listener.onEvent(GameEvent.SHIELD_HIT);
    }

    @Override public void onGeneratorHit(Generator g, Projectile by, boolean destroyed) {
        landed(by);
        double cx = g.getCenterX(), cy = g.getCenterY();
        award(owner(by), destroyed ? 200 : 5);
        effects.explosion(cx, cy, destroyed ? 0xFFB02E : 0x9B5CFF, destroyed ? 30 : 6);
        if (destroyed) {
            effects.shake(0.4, 6);
            effects.floatingText("GENERADOR " + (objective.generatorsTotal() - objective.generatorsLeft()) + "/" + objective.generatorsTotal(), cx, cy - 20, 0xFFE14D, 16f);
            listener.onEvent(GameEvent.PART_DESTROYED);
        } else listener.onEvent(GameEvent.BOSS_HIT);
    }

    @Override public void onHazardDestroyed(Hazard hz, Projectile by) {
        landed(by);
        award(owner(by), 10);
        effects.explosion(hz.getCenterX(), hz.getCenterY(), 0xB0B6D8, 12);
        listener.onEvent(GameEvent.ALIEN_DESTROYED);
    }

    @Override public void onHazardHit(Hazard hz, Player p) {
        effects.explosion(hz.getCenterX(), hz.getCenterY(), 0xB0B6D8, 14);
        damagePlayer(p);
    }

    @Override public void onDroneDestroyed(Drone d, Projectile by) {
        landed(by);
        double cx = d.getCenterX(), cy = d.getY() + d.getHeight() / 2.0;
        award(owner(by), Drone.POINTS);
        effects.explosion(cx, cy, 0xFFB02E, 12);
        effects.floatingText("+" + Drone.POINTS, cx, cy, 0xFFFFFF, 14f);
        listener.onEvent(GameEvent.ALIEN_DESTROYED);
    }

    @Override public void onDroneRam(Drone d, Player p) {
        effects.explosion(d.getCenterX(), d.getY() + 10, 0xFFB02E, 14);
        damagePlayer(p);
    }

    private static int colorOf(AlienType t) {
        return switch (t) { case SQUID -> 0x37E8FF; case CRAB -> 0xFFD93D; case OCTOPUS -> 0xFF4FD8; case ARMORED -> 0x9B5CFF; };
    }

    // ----------------------------------------------------------------- poderes
    private boolean lifeUseful() {
        for (Player p : players) if (!p.isActive() || p.getLives() < GameConfig.MAX_LIVES) return true;
        return false;
    }

    private boolean bombUseful() {
        for (Player p : players) if (p.getBombs() < GameConfig.MAX_BOMBS) return true;
        return false;
    }

    /** Elige el poder que cae. Los avanzados llegan desde el sector 2; la reparación está limitada por sector. */
    private PowerUpType randomType() {
        PowerUpType[] all = PowerUpType.values();
        int[] w = new int[all.length];
        for (PowerUpType t : all) {
            int v = switch (t) {
                case SHIELD -> 22; case RAPID -> 16; case TRIPLE -> 16;
                case LIFE -> lifeUseful() && lifeDrops < GameConfig.LIFE_DROPS_PER_SECTOR ? 10 : 0;
                case BOMB -> bombUseful() ? 14 : 0;
                case CHARGE -> 15; case DASH -> 13;
                case TEAM -> players.size() == 2 ? 12 : 0;
            };
            if (sector < t.minSector()) v = 0;
            w[t.ordinal()] = v;
        }
        int sum = 0; for (int v : w) sum += v;
        int pick = rng.nextInt(sum);
        for (int i = 0; i < w.length; i++) { pick -= w[i]; if (pick < 0) return all[i]; }
        return PowerUpType.SHIELD;
    }

    private int activePickups() {
        int active = 0;
        for (PowerUp pu : pickups) if (pu.isActive()) active++;
        return active;
    }

    private void dropPickup(double cx, double cy, boolean guaranteed) {
        if (activePickups() >= (guaranteed ? 3 : 2)) return;
        spawnDrop(randomType(), cx, cy);
    }

    private void spawnDrop(PowerUpType type, double cx, double cy) {
        PowerUp pu = new PowerUp(type, cx - PowerUp.SIZE / 2.0, cy - PowerUp.SIZE / 2.0);
        pickups.add(pu);
        if (type == PowerUpType.LIFE) lifeDrops++;
        killsSinceDrop = 0;
        effects.ring(cx, cy, pu.getType().getRgb(), 26, 0.4, 3f);
    }

    @Override public void onPickup(Player p, PowerUp pu) {
        PowerUpType t = pu.getType();
        double cx = p.getCenterX(), cy = p.getY();
        award(p, 50);
        wavePowerUps.add(t);
        effects.ring(cx, cy + 12, t.getRgb(), 50, 0.5, 4f);
        for (int i = 0; i < 10; i++) {
            double a = rng.nextDouble() * Math.PI * 2;
            effects.spark(cx, cy + 12, Math.cos(a) * 110, Math.sin(a) * 110 - 30, 0.5, t.getRgb(), 3f);
        }
        switch (t) {
            case SHIELD, RAPID, TRIPLE, CHARGE, DASH -> {
                p.activate(t);
                effects.floatingText(t.getLabel(), cx, cy - 8, t.getRgb(), 14f);
                listener.onEvent(GameEvent.POWERUP_COLLECTED);
            }
            case LIFE -> giveLife(p);
            case BOMB -> {
                if (p.addBomb()) effects.floatingText("+1 BOMBA (" + p.getBombs() + ")", cx, cy - 8, t.getRgb(), 14f);
                else { award(p, 300); effects.floatingText("+300", cx, cy - 8, t.getRgb(), 14f); }
                listener.onEvent(GameEvent.POWERUP_COLLECTED);
            }
            case TEAM -> teamShield(p);
        }
    }

    /** Reparación: revive primero a un compañero eliminado; si no, +1 vida al jugador (tope 5); si ya está al tope, +500 puntos. */
    private void giveLife(Player collector) {
        Player fallen = null;
        for (Player q : players) if (q != collector && !q.isActive()) fallen = q;
        if (fallen != null) {
            revive(fallen, collector);
        } else if (collector.addLife()) {
            effects.floatingText("+1 VIDA", collector.getCenterX(), collector.getY() - 8, 0xFF5C7A, 14f);
        } else {
            award(collector, 500);
            effects.floatingText("+500", collector.getCenterX(), collector.getY() - 8, 0xFF5C7A, 14f);
        }
        listener.onEvent(GameEvent.LIFE_GAINED);
    }

    private void revive(Player fallen, Player near) {
        fallen.revive();
        fallen.setX(near.getX() + (fallen.getIndex() == 0 ? -80 : 80));
        effects.explosion(fallen.getCenterX(), fallen.getY() + 15, 0xFF5C7A, 20);
        effects.floatingText("¡J" + (fallen.getIndex() + 1) + " DE VUELTA!", fallen.getCenterX(), fallen.getY() - 8, 0xFF5C7A, 14f);
    }

    /** Escudo de equipo: reanima al compañero si está eliminado (sin gastar vidas) o le da una barrera breve; el que lo recoge recibe una más corta. */
    private void teamShield(Player collector) {
        Player partner = null;
        for (Player q : players) if (q != collector) partner = q;
        if (partner == null) {                                           // en un jugador: barrera propia breve
            collector.activateShield(6.0, 2);
        } else if (!partner.isActive()) {
            revive(partner, collector);
            collector.activateShield(4.0, 1);
        } else {
            partner.activateShield(8.0, 2);
            collector.activateShield(4.0, 1);
            effects.ring(partner.getCenterX(), partner.getY() + 12, 0x39FF88, 46, 0.5, 4f);
        }
        effects.floatingText("ESCUDO DE EQUIPO", collector.getCenterX(), collector.getY() - 8, 0x39FF88, 14f);
        listener.onEvent(GameEvent.TEAM_SHIELD);
    }

    /** Usa una carga de bomba de {@code p}: sin efecto si no tiene o si no hay nada que atacar. */
    private void useBomb(Player p) {
        if (p.getBombs() <= 0) return;
        boolean fight = phase == Phase.BOSS_FIGHT;
        if (!fight && formation.isEmpty() && ufo == null) return;       // no se desperdicia sin enemigos
        p.useBomb();
        detonateBomb(p, fight);
    }

    /**
     * Bomba de área. Contra una oleada: daña 2 veces a los aliens en un radio alrededor del alien más cercano a la
     * nave. Contra un jefe: daño fijo (no hace nada si está protegido), destruye todos los drones y borra TODOS
     * los disparos enemigos (por eso ayuda a todo el equipo).
     */
    private void detonateBomb(Player collector, boolean fight) {
        double bx, by;
        if (fight && boss != null) {
            bx = boss.getCenterX(); by = boss.getCenterY();
            int dmg = Math.max(10, boss.getMaxHp() / 10);
            if (boss.damage(dmg)) { award(collector, 10 * dmg); effects.floatingText("-" + dmg, bx, by - 20, 0xFFE14D, 20f); }
            else effects.floatingText("¡PROTEGIDO!", bx, by - 20, 0x4DE1FF, 16f);
            for (Drone d : drones) if (d.isActive()) { d.deactivate(); award(collector, Drone.POINTS); effects.explosion(d.getCenterX(), d.getY() + 10, 0xFFB02E, 12); }
            for (Projectile b : bullets) if (b.getOwner() == Projectile.Owner.ENEMY) b.deactivate();
        } else {
            List<Alien> front = formation.frontLine();
            if (front.isEmpty()) { bx = collector.getCenterX(); by = GameConfig.HUD_HEIGHT + 120; }
            else {
                Alien center = front.get(0);
                for (Alien a : front) if (Math.abs(a.getCenterX() - collector.getCenterX()) < Math.abs(center.getCenterX() - collector.getCenterX())) center = a;
                bx = center.getCenterX(); by = center.getY() + center.getHeight() / 2.0;
            }
            for (Alien a : formation.getAliens()) {
                double d = Math.hypot(a.getCenterX() - bx, a.getY() + a.getHeight() / 2.0 - by);
                if (d <= BOMB_RADIUS && a.isActive()) {
                    boolean dead = a.hit();
                    if (!dead) dead = a.hit();
                    scoreAlien(a, dead, collector, false);
                }
            }
            for (Projectile b : bullets) {
                if (b.getOwner() == Projectile.Owner.ENEMY && Math.hypot(b.getX() - bx, b.getY() - by) <= BOMB_RADIUS * 1.3) b.deactivate();
            }
        }
        double r = fight ? 170 : BOMB_RADIUS;
        effects.ring(bx, by, 0xFF8A2B, r, 0.55, 6f);
        effects.ring(bx, by, 0xFFE14D, r * 0.7, 0.4, 4f);
        effects.explosion(bx, by, 0xFF8A2B, 40);
        effects.shake(0.5, 7);
        effects.flash(0.25, 0xFFB02E);
        listener.onEvent(GameEvent.BOMB_EXPLODED);
    }

    // ----------------------------------------------------------------- daño y fin de oleada
    private void damagePlayer(Player p) {
        Player.HitResult r = p.takeHit();
        if (r == Player.HitResult.IGNORED) return;
        double cx = p.getCenterX(), cy = p.getY() + 15;
        if (r == Player.HitResult.ABSORBED) {                       // el escudo absorbió el impacto
            effects.ring(cx, cy, 0x37E8FF, 44, 0.3, 4f);
            effects.explosion(cx, cy - 12, 0x37E8FF, 8);
            listener.onEvent(GameEvent.SHIELD_HIT);
            return;
        }
        livesLostSector++;
        effects.explosion(cx, cy, p.getIndex() == 0 ? 0x2BD9FF : 0xFF4FD8, 30);
        effects.shake(0.4, 6);
        effects.flash(0.4);
        listener.onEvent(GameEvent.PLAYER_HIT);
        // Se desactivan (no se eliminan) porque este método se llama desde el recorrido de colisiones
        for (Projectile b : bullets) if (b.getOwner() == Projectile.Owner.ENEMY) b.deactivate();
        if (p.getLives() <= 0) {
            p.destroyShip();
            effects.explosion(cx, cy, 0xFFFFFF, 36);
            if (players.size() > 1 && !allDown()) {
                effects.floatingText("J" + (p.getIndex() + 1) + " ELIMINADO", cx, p.getY() - 10, 0xFF3B5C, 16f);
            }
        }
        if (allDown()) startDying();
    }

    private boolean allDown() {
        for (Player p : players) if (p.getLives() > 0) return false;
        return true;
    }

    private void invasion() {          // los alienígenas llegaron a las naves: derrota inmediata
        for (Player p : players) {
            effects.explosion(p.getCenterX(), p.getY() + 15, 0xFFFFFF, 30);
            p.kill();
        }
        effects.shake(0.6, 8);
        effects.flash(0.4);
        listener.onEvent(GameEvent.PLAYER_HIT);
        startDying();
    }

    private void startDying() {
        for (Player p : players) p.destroyShip();
        effects.shake(0.9, 10);
        if (ufo != null) { ufo = null; listener.onEvent(GameEvent.UFO_LEFT); }
        phase = Phase.DYING;
        phaseTimer = 1.8;
    }

    private void levelCleared() {
        int waveIndex = waveIdx();
        wavesDone = Math.max(wavesDone, stage);
        sectorKills = Math.max(sectorKills, LevelManager.aliensThroughWave(sector, stage));   // la barra nunca se queda corta
        int bonus = 100 * waveIndex;
        score += bonus;
        for (Player p : players) p.addScore(bonus / players.size());
        effects.floatingText("BONUS +" + bonus, GameConfig.WIDTH / 2.0, 330, 0xFFD93D, 22f);
        // objetivo alternativo: bonus si se cumplió (y en el satélite, según su integridad)
        ObjectiveType ot = objective.getType();
        int objBonus = 0;
        boolean ok = objective.succeeded();
        if (ot != ObjectiveType.ELIMINATE) {
            objectivesTotal++;
            if (ok) {
                objectivesDone++;
                objBonus = switch (ot) {
                    case SURVIVE -> 400 + 20 * (int) Math.round(objective.getTimeTotal());
                    case GENERATORS -> 500 + 50 * objective.generatorsTotal();
                    case SATELLITE -> 600 + 100 * objective.getSatellite().getHp();
                    default -> 0;
                };
                award(null, objBonus);
                for (Player p : players) if (ot == ObjectiveType.SATELLITE && p.isActive()) p.addBomb();   // el satélite a salvo devuelve una bomba a cada piloto
                effects.floatingText("OBJETIVO CUMPLIDO +" + objBonus, GameConfig.WIDTH / 2.0, 360, 0x39FF88, 20f);
                listener.onEvent(GameEvent.OBJECTIVE_DONE);
            }
        }
        List<String> names = new ArrayList<>();
        for (PowerUpType t : wavePowerUps) names.add(t.getLabel());
        for (Player p : players) p.clearWaveBuffs();
        lastSummary = new WaveSummary(sector, stage, waveKills, score - waveStartScore, bonus, names, ot, ok, objBonus);
        bullets.clear();
        pickups.clear();
        if (ufo != null) { ufo = null; listener.onEvent(GameEvent.UFO_LEFT); }
        phase = Phase.LEVEL_CLEAR;
        phaseTimer = WAVE_SUMMARY_TIME;
        listener.onEvent(GameEvent.LEVEL_CLEARED);
    }

    private void afterWaveSummary() { beginUpgradeChoice(); }

    // ----------------------------------------------------------------- jefe
    /**
     * «JEFE INMINENTE». Solo se inicia si no queda ningún enemigo normal activo (formación vacía y sin OVNI);
     * si por cualquier motivo quedara alguno, se vuelve a la oleada y se despeja primero.
     */
    private void beginBossWarning() {
        if (!formation.isEmpty() || ufo != null) { phase = Phase.PLAYING; return; }
        stage = GameConfig.STAGES_PER_SECTOR;
        cfg = LevelManager.forBoss(sector);
        rebuildShields();                                   // barricadas nuevas para la pelea
        bullets.clear(); pickups.clear(); drones.clear(); beams.clear(); hazards.clear();
        objective = new WaveObjective(ObjectiveType.ELIMINATE, sector);
        phase = Phase.BOSS_WARNING;
        phaseTimer = WARNING_TIME;
        effects.flash(0.4, 0xFF1A3C);
        listener.onEvent(GameEvent.BOSS_WARNING);
    }

    private void beginBossIntro() {
        boss = new Boss(LevelManager.bossFor(sector), sector, difficulty, players.size());
        phase = Phase.BOSS_INTRO;
        phaseTimer = Boss.ENTER_TIME;
        listener.onEvent(GameEvent.BOSS_APPEARED);
    }

    private final Boss.World bossWorld = new Boss.World() {
        @Override public void bullet(double x, double y, double vx, double vy) {
            bullets.add(new Projectile(x, y, vx, vy, Projectile.Owner.ENEMY, -1));
            if (bossShotTimer <= 0) { listener.onEvent(GameEvent.ENEMY_SHOT); bossShotTimer = 0.15; }
        }
        @Override public void beam(double x, double warn, double activeSeconds) { beams.add(new BossBeam(x, warn, activeSeconds)); }
        @Override public int drones(int n, double x, double y, boolean v) {
            int live = 0;
            for (Drone d : drones) if (d.isActive()) live++;
            int cap = players.size() == 2 ? 8 : 6;
            int k = Math.min(n, cap - live);
            if (k <= 0) return 0;
            Player t = pickTarget();
            double tx = t != null ? t.getCenterX() : GameConfig.WIDTH / 2.0;
            double vy = Math.min(190, 120 + 8 * (sector - 1)) * (v ? 1.25 : 1.0);
            for (int i = 0; i < k; i++) {
                double off = (i - (k - 1) / 2.0);
                double sx = x + off * 30 - 12;
                if (v) drones.add(new Drone(sx, y, tx + off * 36, 0.08 * i, vy, 0));
                else drones.add(new Drone(sx, y, tx, 0.15 * i, vy, 45));
            }
            return k;
        }
        @Override public Player pickTarget() {
            List<Player> alive = alivePlayers();
            return alive.isEmpty() ? null : alive.get(rng.nextInt(alive.size()));
        }
        @Override public int aliveCount() { return alivePlayers().size(); }
        @Override public int playerCount() { return players.size(); }
        @Override public void signal(Boss.Signal s) {
            switch (s) {
                case TELEGRAPH -> { listener.onEvent(GameEvent.BOSS_TELEGRAPH); }
                case SHIELD_UP, SHIELD_DOWN -> {
                    listener.onEvent(GameEvent.BOSS_SHIELD);
                    effects.ring(boss.getCenterX(), boss.getCenterY(), s == Boss.Signal.SHIELD_UP ? 0x4DE1FF : 0xFFFFFF, 90, 0.5, 5f);
                }
                case PHASE -> { }
            }
        }
    };

    private void stepBoss(double dt) {
        fireAll();
        boss.update(dt, bossWorld);
        if (boss.consumePhaseChange()) onBossPhase();
        for (Drone d : drones) d.update(dt);
        for (Shield s : shields) for (Drone d : drones) if (d.isActive() && !d.isLaunching()) s.crush(d.getBounds());
        for (BossBeam b : beams) {
            if (b.advance(dt)) { listener.onEvent(GameEvent.BOSS_BEAM); effects.shake(0.35, 5); effects.flash(0.12, 0xFFFFFF); }
            if (b.isDangerous()) {
                for (Player p : players) {
                    if (!p.isActive() || p.isDashing()) continue;
                    if (b.getBounds().intersects(p.getBounds()) && b.registerHit(p.getIndex())) damagePlayer(p);
                }
            }
        }
        if (phase != Phase.BOSS_FIGHT) return;                       // un impacto pudo terminar la partida
        for (Projectile b : bullets) b.update(dt);
        for (PowerUp pu : pickups) pu.update(dt);
        collisions.process(bullets, List.of(), null, players, shields, this);
        collisions.processBoss(bullets, boss, this);
        handleDestroyedParts();
        collisions.processDrones(bullets, drones, players, this);
        if (phase == Phase.BOSS_FIGHT) collisions.processPickups(pickups, players, this);
        bullets.removeIf(b -> !b.isActive());
        pickups.removeIf(pu -> !pu.isActive());
        drones.removeIf(d -> !d.isActive());
        beams.removeIf(b -> !b.isActive());
        shields.removeIf(Shield::isDestroyed);
        if (phase == Phase.BOSS_FIGHT && boss.isDefeated()) startBossDefeat();
    }

    /** Cambio de fase del jefe: aviso visual/sonoro, se borran sus disparos y láseres (respiro) y cae una ayuda. */
    private void onBossPhase() {
        listener.onEvent(GameEvent.BOSS_PHASE);
        effects.flash(0.35, 0xFFFFFF);
        effects.shake(0.6, 8);
        effects.ring(boss.getCenterX(), boss.getCenterY(), boss.getType().getRgb(), 140, 0.7, 6f);
        effects.floatingText("FASE " + boss.getPhase(), boss.getCenterX(), boss.getY() + boss.getHeight() + 20, 0xFFD93D, 22f);
        for (Projectile b : bullets) if (b.getOwner() == Projectile.Owner.ENEMY) b.deactivate();
        beams.clear();
        if (activePickups() < 3) {                                   // ayuda: escudo en la fase 2, bomba (o escudo) en la 3
            PowerUpType help = boss.getPhase() == 2 ? PowerUpType.SHIELD : (bombUseful() ? PowerUpType.BOMB : PowerUpType.SHIELD);
            spawnDrop(help, boss.getCenterX(), boss.getY() + boss.getHeight());
        }
    }

    private void startBossDefeat() {
        phase = Phase.BOSS_DEFEAT;
        for (Player p : players) p.clearWaveBuffs();
        phaseTimer = DEFEAT_TIME;
        defeatFx = 0;
        for (Projectile b : bullets) b.deactivate();
        bullets.clear(); beams.clear();
        for (Drone d : drones) effects.explosion(d.getCenterX(), d.getY() + 10, 0xFFB02E, 10);
        drones.clear();
        effects.flash(0.5, 0xFFFFFF);
        effects.shake(1.2, 10);
        listener.onEvent(GameEvent.BOSS_DEFEATED);
    }

    private void stepBossDefeat(double dt) {
        phaseTimer -= dt;
        defeatFx -= dt;
        if (defeatFx <= 0) {                                         // explosiones en cadena por todo el casco
            defeatFx = 0.09;
            double ex = boss.getX() + rng.nextDouble() * boss.getWidth(), ey = boss.getY() + rng.nextDouble() * boss.getHeight();
            effects.explosion(ex, ey, rng.nextBoolean() ? boss.getType().getRgb() : 0xFFB02E, 16);
            effects.shake(0.15, 5);
        }
        if (phaseTimer <= 0) finishSector();
    }

    /** Fin del jefe: puntos y recompensa por jefe, y pantalla de victoria (el jugador decide cuándo continuar). */
    private void finishSector() {
        int bossPoints = 1500 * sector;
        score += bossPoints;
        for (Player p : players) p.addScore(bossPoints / players.size());
        bossesDefeated++;
        boolean finalBoss = boss.getType().isFinal();
        List<String> rewards = new ArrayList<>();
        rewards.add("+" + bossPoints + " PUNTOS");
        switch (boss.getType()) {
            case DESTRUCTOR -> {
                for (Player p : players) if (p.isActive()) { if (!p.addBomb()) award(p, 300); }
                rewards.add("+1 BOMBA PARA CADA PILOTO");
            }
            case CARRIER -> {
                for (Player p : players) if (p.isActive()) p.addLife();
                rewards.add("REPARACIÓN: +1 VIDA PARA CADA PILOTO");
            }
            case CORE -> {
                pendingCoreReward = true;
                rewards.add("MEJORA: ESCUDO + DISPARO CARGADO AL EMPEZAR EL SIGUIENTE SECTOR");
            }
            case LEVIATHAN -> {
                score += 10000;
                for (Player p : players) { p.addScore(10000 / players.size()); if (p.isActive()) { p.addLife(); if (!p.addBomb()) p.addScore(0); } }
                pendingCoreReward = true;
                campaignComplete = true;
                rewards.add("CORONA DE LA CAMPAÑA: +10000 PUNTOS");
                rewards.add("+1 VIDA Y +1 BOMBA PARA CADA PILOTO");
                rewards.add("MEJORA: ESCUDO + DISPARO CARGADO SI CONTINÚAS EN EL MODO INFINITO");
            }
        }
        if (players.size() == 2) rewards.add("EL COMPAÑERO ELIMINADO VUELVE AL SIGUIENTE SECTOR");
        int sectorScore = score - sectorStartScore;
        SectorEvaluation ev = evaluate(finalBoss);
        score += ev.rankBonus();
        for (Player p : players) p.addScore(ev.rankBonus() / players.size());
        lastEvaluation = ev;
        String prev = knownRanks.get(sector);
        List<Medal> fresh = new ArrayList<>();
        for (Medal m : ev.medals()) if (!knownMedals.contains(m)) fresh.add(m);
        knownMedals.addAll(ev.medals());
        if (SectorEvaluation.rankValue(ev.rank()) > SectorEvaluation.rankValue(prev)) knownRanks.put(sector, ev.rank());
        sectorReport = new SectorReport(sector, boss.getName(), sectorScore, bossPoints + (finalBoss ? 10000 : 0), score, rewards, ev, fresh, campaignComplete, prev);
        phase = Phase.SECTOR_CLEAR;
        phaseTimer = 0;
        listener.onSectorEvaluated(ev, campaignComplete);
        listener.onEvent(GameEvent.SECTOR_CLEARED);
        if (campaignComplete) listener.onEvent(GameEvent.CAMPAIGN_COMPLETE);
    }

    /**
     * Evalúa el sector: precisión (40 pts), tiempo frente al de referencia (30 pts) y vidas perdidas (30 pts) → rango S/A/B/C
     * (≥88, ≥72, ≥52) con bonus de puntos, más las medallas del sector.
     */
    private SectorEvaluation evaluate(boolean finalBoss) {
        int shots = Math.max(0, sectorShots), hits = Math.min(Math.max(0, sectorHits), shots);
        int accPct = shots == 0 ? 0 : (int) Math.round(100.0 * hits / shots);
        int par = LevelManager.parSeconds(sector), secs = (int) Math.round(sectorTime);
        int livesLeft = 0;
        for (Player p : players) livesLeft += Math.max(0, p.getLives());
        double accPts = 40 * Math.max(0, Math.min(1, (accPct - 30) / 60.0));
        double timePts = 30 * Math.max(0, Math.min(1, 2 - secs / (double) par));
        double lifePts = 30 * Math.max(0, Math.min(1, 1 - livesLostSector / (double) Math.max(1, difficulty.getLives() * players.size())));
        int points = (int) Math.round(accPts + timePts + lifePts);
        String rank = SectorEvaluation.rankFor(points);
        List<Medal> medals = new ArrayList<>();
        if (accPct >= 75 && shots >= 40) medals.add(Medal.FRANCOTIRADOR);
        if (secs <= 0.8 * par) medals.add(Medal.RELAMPAGO);
        if (livesLostSector == 0) medals.add(Medal.INTACTO);
        if (objectivesTotal > 0 && objectivesDone == objectivesTotal) medals.add(Medal.MISIONERO);
        if (finalBoss) medals.add(Medal.CAMPEON);
        if (sector >= 8) medals.add(Medal.VETERANO);
        return new SectorEvaluation(sector, accPct, shots, hits, secs, par, livesLostSector, livesLeft, points, rank, SectorEvaluation.bonusFor(rank), medals, objectivesDone, objectivesTotal);
    }

    /** ¿Se puede continuar desde la pantalla de victoria de sector? (pasado el tiempo mínimo de lectura). */
    public boolean canContinue() { return phase == Phase.SECTOR_CLEAR && phaseTimer >= SECTOR_CLEAR_MIN; }

    /** Pasa al siguiente sector (tras el jefe final, entra en el modo infinito). Los jugadores eliminados regresan con 1 vida. @return false si todavía no se puede continuar */
    public boolean continueCampaign() {
        if (!canContinue()) return false;
        sector++; stage = 1;
        endless = LevelManager.isEndless(sector);
        beginSector();
        for (Player p : players) {
            if (!p.isActive()) p.revive();
            if (pendingCoreReward) { p.activate(PowerUpType.CHARGE); p.activate(PowerUpType.SHIELD); }
        }
        pendingCoreReward = false;
        sectorReport = null;
        buildLevel();
        return true;
    }

    /** Termina la partida tras completar la campaña (en lugar de seguir en el modo infinito): guarda el resultado como campaña completada. */
    public boolean endCampaign() {
        if (!canContinue() || !campaignComplete) return false;
        phase = Phase.GAME_OVER;
        int[] each = new int[players.size()];
        for (Player p : players) each[p.getIndex()] = p.getScore();
        listener.onGameOver(new GameResult(score, getLevel(), score > 0 && score > highScoreAtStart, players.size(), each, sector, true));
        return true;
    }

    // ----------------------------------------------------------------- acceso de lectura para GUI y pruebas
    public Phase getPhase() { return phase; }
    public double getPhaseTimer() { return phaseTimer; }
    public int getPlayerCount() { return players.size(); }
    public List<Player> getPlayers() { return players; }
    /** Primer jugador (compatibilidad con el modo individual). */
    public Player getPlayer() { return players.get(0); }
    public AlienFormation getFormation() { return formation; }
    public List<Alien> getAliens() { return formation.getAliens(); }
    public List<Shield> getShields() { return shields; }
    public List<Projectile> getBullets() { return bullets; }
    public List<PowerUp> getPickups() { return pickups; }
    public List<Drone> getDrones() { return drones; }
    public List<BossBeam> getBeams() { return beams; }
    public Ufo getUfo() { return ufo; }
    public Boss getBoss() { return boss; }
    public EffectsManager getEffects() { return effects; }
    public InputState getInput(int playerIndex) { return inputs[playerIndex]; }
    public InputState getInput() { return inputs[0]; }
    public LevelConfig getLevelConfig() { return cfg; }
    public int getScore() { return score; }
    public int getSector() { return sector; }
    /** Etapa del sector: 1..5 = oleadas, 6 = jefe. */
    public int getStage() { return stage; }
    /** Oleada actual (1..5); durante el jefe devuelve 5 (la última). */
    public int getWave() { return Math.min(stage, GameConfig.WAVES_PER_SECTOR); }
    public boolean isBossStage() { return stage > GameConfig.WAVES_PER_SECTOR; }
    /** Nivel global: (sector-1)·6 + etapa. */
    public int getLevel() { return LevelManager.levelNumber(sector, stage); }
    public int getBossesDefeated() { return bossesDefeated; }
    public WaveObjective getObjective() { return objective; }
    public List<Hazard> getHazards() { return hazards; }
    public SectorEvaluation getLastEvaluation() { return lastEvaluation; }
    public boolean isEndless() { return endless; }
    public boolean isCampaignComplete() { return campaignComplete; }
    public double getSectorTime() { return sectorTime; }
    public int getSectorShots() { return sectorShots; }
    public int getSectorHits() { return Math.min(sectorHits, sectorShots); }
    public int getLivesLostSector() { return livesLostSector; }
    /** Historial guardado (mejor rango por sector y medallas) para marcar lo nuevo en la pantalla de victoria. */
    public void setKnownProgress(Map<Integer, String> ranks, Set<Medal> medals) {
        knownRanks = new HashMap<>(ranks);
        knownMedals = medals.isEmpty() ? EnumSet.noneOf(Medal.class) : EnumSet.copyOf(medals);
    }
    public WaveSummary getLastWaveSummary() { return lastSummary; }
    public SectorReport getSectorReport() { return sectorReport; }
    public int getHighScoreAtStart() { return highScoreAtStart; }
    public int getHighScoreDisplay() { return Math.max(highScoreAtStart, score); }
    public Difficulty getDifficulty() { return difficulty; }

    /**
     * Progreso de la campaña hacia el jefe del sector (0..1): enemigos eliminados + un bonus por cada oleada
     * completada. Se calcula en el momento, por lo que refleja de inmediato cualquier baja o fin de oleada.
     */
    public double getCampaignProgress() {
        if (stage > GameConfig.WAVES_PER_SECTOR) return 1.0;
        int total = LevelManager.sectorAlienTotal(sector) + GameConfig.WAVES_PER_SECTOR * LevelManager.WAVE_BONUS_UNITS;
        int done = sectorKills + wavesDone * LevelManager.WAVE_BONUS_UNITS;
        return Math.max(0, Math.min(1.0, done / (double) total));
    }

    /** Sólo para pruebas: fuerza la aparición inmediata del OVNI. */
    public void forceUfo(boolean fromLeft) {
        ufo = new Ufo(fromLeft, 3, 120);
        listener.onEvent(GameEvent.UFO_APPEARED);
    }

    /** Sólo para pruebas: coloca una cápsula en pantalla. */
    public PowerUp spawnPickup(PowerUpType type, double x, double y) {
        PowerUp pu = new PowerUp(type, x, y);
        pickups.add(pu);
        return pu;
    }
}

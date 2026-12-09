package com.spaceinvaders.managers;

import com.spaceinvaders.config.GameConfig;
import com.spaceinvaders.entities.AlienType;
import com.spaceinvaders.entities.BossType;
import com.spaceinvaders.exceptions.InvalidGameConfigurationException;
import com.spaceinvaders.game.LevelConfig;
import com.spaceinvaders.game.ObjectiveType;

import java.util.ArrayList;
import java.util.List;

import static com.spaceinvaders.entities.AlienType.*;

/**
 * Genera la configuración de cada oleada y organiza la campaña. {@link #forLevel(int)} es la curva de dificultad
 * (tres oleadas diseñadas a mano y crecimiento continuo después); {@link #forWave(int, int)} la reparte en sectores:
 * cada sector sube 3 puntos de dificultad, así que sus 5 oleadas se solapan con las del sector anterior y cada
 * sector termina con un jefe distinto (Destructor, Portador, Núcleo y vuelta a empezar, más difíciles).
 */
public final class LevelManager {
    private LevelManager() { }

    private static final String[] SECTOR_NAMES = {"ÓRBITA BAJA", "CINTURÓN DE ASTEROIDES", "NEBULOSA DEL NÚCLEO", "FRONTERA ROJA", "ABISMO ESTELAR", "AGUJERO NEGRO"};
    private static final int[] SECTOR_TINTS = {0x16307A, 0x4A1B7A, 0x0F4A5A, 0x7A1B2B, 0x5A4A12, 0x1B5A2B};
    /** Unidades de progreso que vale completar una oleada, además de eliminar a sus enemigos. */
    public static final int WAVE_BONUS_UNITS = 5;

    public static String sectorName(int sector) { return sector >= 1 && sector <= SECTOR_NAMES.length ? SECTOR_NAMES[sector - 1] : "SECTOR " + sector; }
    /** Nivel global: cada sector tiene 5 oleadas (etapas 1-5) y el jefe (etapa 6). */
    public static int levelNumber(int sector, int stage) { return (sector - 1) * GameConfig.STAGES_PER_SECTOR + stage; }
    public static int sectorOfLevel(int level) { return (Math.max(1, level) - 1) / GameConfig.STAGES_PER_SECTOR + 1; }
    /** Índice en la curva de dificultad de la oleada {@code wave} del sector. */
    public static int waveIndex(int sector, int wave) { return (sector - 1) * 3 + wave; }
    private static final BossType[] REGULAR = {BossType.DESTRUCTOR, BossType.CARRIER, BossType.CORE};
    /** Sectores 1-3: Destructor, Portador y Núcleo; sector 4: el Leviatán (jefe final único); infinito (5+): los tres jefes en ciclo, más duros. */
    public static BossType bossFor(int sector) {
        if (sector == GameConfig.CAMPAIGN_SECTORS) return BossType.LEVIATHAN;
        if (sector < GameConfig.CAMPAIGN_SECTORS) return REGULAR[(sector - 1) % 3];
        return REGULAR[(sector - GameConfig.CAMPAIGN_SECTORS - 1) % 3];
    }
    public static boolean isFinalSector(int sector) { return sector == GameConfig.CAMPAIGN_SECTORS; }
    public static boolean isEndless(int sector) { return sector > GameConfig.CAMPAIGN_SECTORS; }

    private static final ObjectiveType[] ALT = {ObjectiveType.SURVIVE, ObjectiveType.GENERATORS, ObjectiveType.SATELLITE};
    /** Objetivo de la oleada: las impares eliminan enemigos; las pares rotan entre sobrevivir, generadores y satélite según el sector. */
    public static ObjectiveType objectiveFor(int sector, int wave) {
        if (wave != 2 && wave != 4) return ObjectiveType.ELIMINATE;
        return ALT[((sector - 1) * 2 + (wave / 2 - 1)) % 3];
    }
    public static int surviveSeconds(int sector) { return Math.min(40, 22 + 3 * (sector - 1)); }
    public static int generatorCount(int sector) { return sector >= 3 ? 3 : 2; }
    public static int generatorHp(int sector) { return Math.min(14, 5 + sector); }
    /** Tiempo de referencia (s) del sector para la evaluación. */
    public static int parSeconds(int sector) { return Math.min(420, 200 + 20 * (sector - 1)); }

    /** Configuración de la oleada {@code wave} (1..5) del sector. @throws InvalidGameConfigurationException (no comprobada) si sector u oleada son inválidos */
    public static LevelConfig forWave(int sector, int wave) {
        if (sector < 1 || wave < 1 || wave > GameConfig.WAVES_PER_SECTOR)
            throw new InvalidGameConfigurationException("Sector/oleada inválidos: " + sector + "/" + wave);
        LevelConfig b = forLevel(waveIndex(sector, wave));
        int tint = SECTOR_TINTS[(sector - 1) % SECTOR_TINTS.length];
        int shade = (int) (((tint >> 16 & 255) + 6 * wave) & 255) << 16 | (tint >> 8 & 255) << 8 | (tint & 255);
        return new LevelConfig(levelNumber(sector, wave), sectorName(sector) + " · OLEADA " + wave, b.rows(), b.cols(), b.rowTypes(),
                b.baseSpeed(), b.fireInterval(), b.maxEnemyBullets(), b.ufoMinDelay(), b.ufoMaxDelay(), shade);
    }

    /** Configuración (sin aliens) de la pelea contra el jefe del sector. */
    public static LevelConfig forBoss(int sector) {
        return new LevelConfig(levelNumber(sector, GameConfig.STAGES_PER_SECTOR), "JEFE · " + bossFor(sector).getLabel(), 0, 0, new AlienType[0],
                0, 1, 0, 99, 99, 0x3A0A18);
    }

    /** Enemigos normales de las oleadas 1..{@code upToWave} del sector (para la barra de progreso). */
    public static int aliensThroughWave(int sector, int upToWave) {
        int n = 0;
        for (int w = 1; w <= Math.min(upToWave, GameConfig.WAVES_PER_SECTOR); w++) { LevelConfig c = forWave(sector, w); n += c.rows() * c.cols(); }
        return n;
    }
    public static int sectorAlienTotal(int sector) { return aliensThroughWave(sector, GameConfig.WAVES_PER_SECTOR); }

    /** @throws InvalidGameConfigurationException (no comprobada) si {@code level < 1} */
    public static LevelConfig forLevel(int level) {
        if (level < 1) throw new InvalidGameConfigurationException("El nivel debe ser >= 1 (recibido: " + level + ").");
        double ufoMin = GameConfig.UFO_POINTS_MIN_DELAY, ufoMax = GameConfig.UFO_POINTS_MAX_DELAY;
        switch (level) {
            case 1: return new LevelConfig(1, "PATRULLA ORBITAL", 4, 8,
                    new AlienType[]{SQUID, CRAB, CRAB, OCTOPUS}, 45, 1.7, 2, ufoMin, ufoMax, 0x16307A);
            case 2: return new LevelConfig(2, "CINTURÓN DE ASTEROIDES", 5, 9,
                    new AlienType[]{ARMORED, SQUID, CRAB, OCTOPUS, OCTOPUS}, 56, 1.45, 3, ufoMin, ufoMax, 0x5A1B7A);
            case 3: return new LevelConfig(3, "FLOTA ACORAZADA", 5, 10,
                    new AlienType[]{ARMORED, ARMORED, CRAB, CRAB, OCTOPUS}, 66, 1.2, 4, ufoMin, ufoMax, 0x7A1B2B);
            default: break;
        }
        // A partir del nivel 4 la dificultad crece de forma continua (con topes razonables)
        int extra = level - 3;
        int rows = Math.min(6, 5 + extra / 3);
        int cols = Math.min(11, 10 + extra / 3);
        int armoredRows = Math.min(rows - 2, 2 + extra / 2);
        AlienType[] cycle = {SQUID, CRAB, CRAB, OCTOPUS, OCTOPUS, OCTOPUS};
        List<AlienType> types = new ArrayList<>();
        for (int r = 0; r < rows; r++) types.add(r < armoredRows ? ARMORED : cycle[(r - armoredRows) % cycle.length]);
        int[] tints = {0x0F5A5A, 0x6B4A12, 0x1B5A2B, 0x5A1B5A};
        return new LevelConfig(level, "INVASIÓN TOTAL " + (level - 3), rows, cols, types.toArray(new AlienType[0]),
                Math.min(125, 66 + 8 * extra), Math.max(0.45, 1.2 - 0.08 * extra), Math.min(7, 4 + extra / 2),
                ufoMin, ufoMax, tints[extra % tints.length]);
    }
}

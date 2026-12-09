package com.spaceinvaders.game;

import com.spaceinvaders.config.GameConfig;
import com.spaceinvaders.entities.Generator;
import com.spaceinvaders.entities.Satellite;
import com.spaceinvaders.managers.LevelManager;

import java.util.ArrayList;
import java.util.List;

/** Estado del objetivo de la oleada actual (temporizador de supervivencia, satélite a proteger o generadores a destruir). */
public class WaveObjective {
    private final ObjectiveType type;
    private final double timeTotal;
    private double timeLeft;
    private final Satellite satellite;
    private final List<Generator> generators = new ArrayList<>();
    private boolean satelliteLost, done;

    public WaveObjective(ObjectiveType type, int sector) {
        this.type = type;
        this.timeTotal = type == ObjectiveType.SURVIVE ? LevelManager.surviveSeconds(sector) : 0;
        this.timeLeft = timeTotal;
        this.satellite = type == ObjectiveType.SATELLITE ? new Satellite((GameConfig.WIDTH - Satellite.WIDTH) / 2.0) : null;
        if (type == ObjectiveType.GENERATORS) {
            int n = LevelManager.generatorCount(sector);
            for (int i = 0; i < n; i++)
                generators.add(new Generator(GameConfig.WIDTH * (i + 1) / (n + 1.0) - Generator.WIDTH / 2.0, 392, LevelManager.generatorHp(sector)));
        }
    }

    public ObjectiveType getType() { return type; }
    public double getTimeTotal() { return timeTotal; }
    public double getTimeLeft() { return Math.max(0, timeLeft); }
    public Satellite getSatellite() { return satellite; }
    public List<Generator> getGenerators() { return generators; }
    public boolean isSatelliteLost() { return satelliteLost; }
    public void markSatelliteLost() { satelliteLost = true; }
    public boolean isDone() { return done; }
    public void markDone() { done = true; }
    public int generatorsLeft() { int n = 0; for (Generator g : generators) if (!g.isDestroyed()) n++; return n; }
    public int generatorsTotal() { return generators.size(); }
    public boolean allGeneratorsDown() { return type == ObjectiveType.GENERATORS && generatorsLeft() == 0; }
    public boolean timeUp() { return type == ObjectiveType.SURVIVE && timeLeft <= 0; }

    /** @return true si el objetivo se cumplió bien (el satélite sigue vivo; los demás tipos siempre) */
    public boolean succeeded() { return type != ObjectiveType.SATELLITE || !satelliteLost; }

    public void update(double dt) {
        if (type == ObjectiveType.SURVIVE && timeLeft > 0) timeLeft -= dt;
        if (satellite != null) satellite.update(dt);
        for (Generator g : generators) g.update(dt);
    }
}

package com.spaceinvaders.managers;

import com.spaceinvaders.audio.SoundManager;
import com.spaceinvaders.persistence.DataLocator;
import com.spaceinvaders.persistence.DataRepository;

/** Servicios compartidos de la aplicación (recursos, audio y puntuaciones) inyectados a las pantallas. */
public record AppContext(ResourceManager resources, SoundManager sound, ScoreManager scores) {
    /** Construye el contexto: carga recursos, abre la persistencia (recuperando datos previos) y prepara el audio. */
    public static AppContext create() { return create(new DataRepository(DataLocator.resolveDataFile())); }

    public static AppContext create(DataRepository repo) {
        ResourceManager res = new ResourceManager();
        ScoreManager scores = new ScoreManager(repo);
        SoundManager sound = new SoundManager(res);
        sound.loadAll();
        sound.applySettings(scores.getSettings());
        return new AppContext(res, sound, scores);
    }
}

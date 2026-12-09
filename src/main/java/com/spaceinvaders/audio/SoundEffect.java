package com.spaceinvaders.audio;

/** Catálogo de sonidos del juego: archivo WAV, número de copias simultáneas y si es un bucle. */
public enum SoundEffect {
    SHOOT("shoot.wav", 3, false), SHOOT_P2("shoot2.wav", 3, false), ENEMY_SHOOT("enemy_shoot.wav", 2, false),
    EXPLOSION("explosion.wav", 3, false), ARMOR_HIT("armor_hit.wav", 2, false), HIT("hit.wav", 1, false),
    SHIELD_HIT("shield_hit.wav", 2, false), UFO("ufo.wav", 1, true), UFO_HIT("ufo_hit.wav", 1, false),
    POWERUP("powerup.wav", 2, false), POWERUP_END("powerup_end.wav", 2, false), LIFE_UP("life_up.wav", 1, false),
    BOMB("bomb.wav", 1, false), LEVEL_UP("level_up.wav", 1, false), GAME_OVER("game_over.wav", 1, false),
    CLICK("click.wav", 2, false),
    // --- campaña, jefes y poderes
    BOSS_WARNING("boss_warning.wav", 1, false), BOSS_ROAR("boss_roar.wav", 1, false), BOSS_TELEGRAPH("boss_telegraph.wav", 2, false),
    BOSS_BEAM("boss_beam.wav", 1, false), BOSS_HIT("boss_hit.wav", 3, false), BOSS_PHASE("boss_phase.wav", 1, false),
    BOSS_DEATH("boss_death.wav", 1, false), SECTOR_CLEAR("sector_clear.wav", 1, false),
    CHARGE_READY("charge_ready.wav", 1, false), CHARGE_SHOT("charge_shot.wav", 2, false), DASH("dash.wav", 2, false), TEAM("team.wav", 1, false);

    private final String file; private final int copies; private final boolean loop;
    SoundEffect(String file, int copies, boolean loop) { this.file = file; this.copies = copies; this.loop = loop; }
    public String getPath() { return "/sounds/" + file; }
    public int getCopies() { return copies; }
    public boolean isLoop() { return loop; }
}

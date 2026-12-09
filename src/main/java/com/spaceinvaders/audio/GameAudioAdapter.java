package com.spaceinvaders.audio;

import com.spaceinvaders.game.GameEvent;

/** Traduce los eventos del motor a sonidos concretos (así el motor no depende del audio). */
public class GameAudioAdapter {
    private final SoundManager sound;
    public GameAudioAdapter(SoundManager sound) { this.sound = sound; }

    public void handle(GameEvent e) {
        switch (e) {
            case PLAYER_SHOT -> sound.play(SoundEffect.SHOOT);
            case PLAYER2_SHOT -> sound.play(SoundEffect.SHOOT_P2);
            case ENEMY_SHOT -> sound.play(SoundEffect.ENEMY_SHOOT);
            case ALIEN_DESTROYED -> sound.play(SoundEffect.EXPLOSION);
            case ALIEN_DAMAGED -> sound.play(SoundEffect.ARMOR_HIT);
            case PLAYER_HIT -> sound.play(SoundEffect.HIT);
            case SHIELD_HIT -> sound.play(SoundEffect.SHIELD_HIT);
            case UFO_APPEARED -> sound.startUfo();
            case UFO_LEFT -> sound.stopUfo();
            case UFO_DESTROYED -> { sound.stopUfo(); sound.play(SoundEffect.UFO_HIT); }
            case POWERUP_COLLECTED -> sound.play(SoundEffect.POWERUP);
            case POWERUP_EXPIRED -> sound.play(SoundEffect.POWERUP_END);
            case LIFE_GAINED -> sound.play(SoundEffect.LIFE_UP);
            case BOMB_EXPLODED -> sound.play(SoundEffect.BOMB);
            case LEVEL_CLEARED -> { sound.stopUfo(); sound.play(SoundEffect.LEVEL_UP); }
            case GAME_OVER -> { sound.stopUfo(); sound.play(SoundEffect.GAME_OVER); }
            case BOSS_WARNING -> { sound.stopUfo(); sound.play(SoundEffect.BOSS_WARNING); }
            case BOSS_APPEARED -> sound.play(SoundEffect.BOSS_ROAR);
            case BOSS_TELEGRAPH -> sound.play(SoundEffect.BOSS_TELEGRAPH);
            case BOSS_BEAM -> sound.play(SoundEffect.BOSS_BEAM);
            case BOSS_HIT -> sound.play(SoundEffect.BOSS_HIT);
            case BOSS_PHASE -> sound.play(SoundEffect.BOSS_PHASE);
            case BOSS_SHIELD -> sound.play(SoundEffect.SHIELD_HIT);
            case BOSS_DEFEATED -> sound.play(SoundEffect.BOSS_DEATH);
            case SECTOR_CLEARED -> sound.play(SoundEffect.SECTOR_CLEAR);
            case CHARGE_READY -> sound.play(SoundEffect.CHARGE_READY);
            case CHARGED_SHOT -> sound.play(SoundEffect.CHARGE_SHOT);
            case DASH_USED -> sound.play(SoundEffect.DASH);
            case TEAM_SHIELD -> sound.play(SoundEffect.TEAM);
            case UPGRADE_OFFERED, UPGRADE_CHOSEN -> sound.play(SoundEffect.POWERUP);
            case OBJECTIVE_DONE -> sound.play(SoundEffect.LEVEL_UP);
            case OBJECTIVE_FAILED -> sound.play(SoundEffect.HIT);
            case HAZARD_WARNING -> sound.play(SoundEffect.BOSS_TELEGRAPH);
            case PART_DESTROYED -> sound.play(SoundEffect.EXPLOSION);
            case SYNC_HIT -> sound.play(SoundEffect.CHARGE_READY);
            case CAMPAIGN_COMPLETE -> sound.play(SoundEffect.SECTOR_CLEAR);
        }
    }
}

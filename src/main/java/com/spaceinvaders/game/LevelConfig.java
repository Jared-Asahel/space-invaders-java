package com.spaceinvaders.game;

import com.spaceinvaders.entities.AlienType;

/**
 * Parámetros inmutables de un nivel.
 * @param rowTypes tipo de alienígena de cada fila (de arriba hacia abajo)
 * @param baseSpeed velocidad horizontal inicial (px/s) de la formación
 * @param fireInterval segundos medios entre disparos enemigos
 * @param tintRgb color de ambientación del fondo
 */
public record LevelConfig(int number, String name, int rows, int cols, AlienType[] rowTypes, double baseSpeed,
                          double fireInterval, int maxEnemyBullets, double ufoMinDelay, double ufoMaxDelay, int tintRgb) { }

package com.spaceinvaders.entities;

/** Jefes de la campaña: nombre, sprite, tamaño, vida base, altura de combate y color. Se repiten (más duros) a partir del sector 4. */
public enum BossType {
    DESTRUCTOR("DESTRUCTOR", "boss_destroyer", 150, 60, 70, 130, 0xFF4F6D, "NAVE PESADA · RÁFAGAS EN ABANICO Y CAÑÓN LÁSER"),
    CARRIER("PORTADOR", "boss_carrier", 168, 63, 90, 124, 0xFFB02E, "SE DESPLAZA POR LA PANTALLA Y LANZA DRONES"),
    CORE("NÚCLEO", "boss_core", 105, 90, 110, 130, 0x4DE1FF, "ALTERNA ESCUDO ACTIVO Y VULNERABLE"),
    LEVIATHAN("LEVIATÁN", "boss_final", 198, 93, 230, 150, 0xB03BFF, "JEFE FINAL · DESTRUYE SUS PILARES A LA VEZ PARA ROMPER EL ESCUDO");

    private final String label, sprite, subtitle; private final int width, height, baseHp, homeY, rgb;
    BossType(String label, String sprite, int width, int height, int baseHp, int homeY, int rgb, String subtitle) {
        this.label = label; this.sprite = sprite; this.width = width; this.height = height;
        this.baseHp = baseHp; this.homeY = homeY; this.rgb = rgb; this.subtitle = subtitle;
    }
    public String getLabel() { return label; }
    /** true solo para el jefe final único de la campaña. */
    public boolean isFinal() { return this == LEVIATHAN; }
    public String getSubtitle() { return subtitle; }
    public int getWidth() { return width; }
    public int getHeight() { return height; }
    public int getBaseHp() { return baseHp; }
    public int getHomeY() { return homeY; }
    public int getRgb() { return rgb; }
    /** Ruta del sprite del fotograma 1 ó 2. */
    public String getSpritePath(int frame) { return "/images/" + sprite + "_" + frame + ".png"; }
}

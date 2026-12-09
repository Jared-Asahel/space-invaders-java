package com.spaceinvaders.entities;

/**
 * Mejoras que se eligen entre oleadas (una de tres). «TODA LA PARTIDA» se acumula hasta {@code maxStacks} veces y se
 * aplica a quien la elige; «PRÓXIMA OLEADA» dura solo la siguiente oleada. Las descripciones llevan los números reales.
 */
public enum UpgradeType {
    REACTOR("REACTOR RÁPIDO", "CADENCIA DE DISPARO +15 %", false, 3, 0xFFD93D),
    CARGADOR("CARGADOR AMPLIADO", "+1 DISPARO SIMULTÁNEO EN PANTALLA", false, 2, 0x37E8FF),
    PROPULSORES("PROPULSORES", "VELOCIDAD DE LA NAVE +10 %", false, 3, 0x39FF88),
    CASCO("CASCO REFORZADO", "+0,75 S DE INVULNERABILIDAD TRAS UN IMPACTO", false, 2, 0xFF5C7A),
    ESCUDO_PLUS("GENERADOR DE ESCUDO", "LOS ESCUDOS DURAN +4 S", false, 2, 0x4DE1FF),
    ARSENAL("ARSENAL", "+1 BOMBA AHORA Y CAPACIDAD MÁXIMA +1", false, 2, 0xFF8A2B),
    CAPACITOR("CAPACITOR", "DISPARO CARGADO 30 % MÁS RÁPIDO Y +10 S DE DURACIÓN", false, 2, 0x9B5CFF),
    CHATARRERO("CHATARRERO", "PUNTOS +25 %", false, 2, 0xFFE08A),
    SUERTE("SUERTE", "LAS CÁPSULAS CAEN +35 % MÁS A MENUDO", false, 2, 0xFF4FD8),

    ESCUDO_ARRANQUE("ESCUDO DE ARRANQUE", "EMPIEZAS LA OLEADA CON ESCUDO (10 S)", true, 1, 0x37E8FF),
    PUNTOS_DOBLES("PUNTOS DOBLES", "TODOS LOS PUNTOS ×2 DURANTE LA PRÓXIMA OLEADA", true, 1, 0xFFE08A),
    ENEMIGOS_LENTOS("CAMPO DE RALENTIZACIÓN", "LOS ENEMIGOS SE MUEVEN UN 25 % MÁS LENTOS EN LA PRÓXIMA OLEADA", true, 1, 0x39FF88),
    CARGA_ARRANQUE("CARGA DE ARRANQUE", "EMPIEZAS LA OLEADA CON DISPARO CARGADO (25 S)", true, 1, 0x4DE1FF),
    ESQUIVA_ARRANQUE("IMPULSO DE ARRANQUE", "EMPIEZAS LA OLEADA CON ESQUIVA (30 S)", true, 1, 0x9B5CFF);

    private final String label, description; private final boolean wave; private final int maxStacks, rgb;
    UpgradeType(String label, String description, boolean wave, int maxStacks, int rgb) {
        this.label = label; this.description = description; this.wave = wave; this.maxStacks = maxStacks; this.rgb = rgb;
    }
    public String getLabel() { return label; }
    public String getDescription() { return description; }
    /** true = dura solo la siguiente oleada; false = toda la partida. */
    public boolean isWaveOnly() { return wave; }
    public String getScopeLabel() { return wave ? "PRÓXIMA OLEADA" : "TODA LA PARTIDA"; }
    public int getMaxStacks() { return maxStacks; }
    public int getRgb() { return rgb; }
}

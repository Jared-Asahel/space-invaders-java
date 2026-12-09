package com.spaceinvaders.entities;

/**
 * Poderes que sueltan los enemigos: etiqueta, duración (0 = instantáneo), sprite, color y alcance.
 * <ul>
 *   <li>Con tiempo: ESCUDO, DISPARO RÁPIDO, DISPARO TRIPLE, DISPARO CARGADO y ESQUIVA (afectan a quien los recoge).</li>
 *   <li>Instantáneos: REPARACIÓN (+1 vida, limitada por sector), BOMBA (+1 carga que se usa con tecla; barre todo el
 *       campo, por eso es «de equipo») y ESCUDO DE EQUIPO (solo cooperativo: protege o reanima al compañero).</li>
 * </ul>
 * El DISPARO CARGADO es incompatible con RÁPIDO y TRIPLE: recoger uno reemplaza a los otros (no se acumulan).
 */
public enum PowerUpType {
    SHIELD("ESCUDO", 10.0, "pu_shield", 0x37E8FF, false, "ABSORBE 2 IMPACTOS, TAMBIÉN DE JEFES"),
    RAPID("DISPARO RÁPIDO", 8.0, "pu_rapid", 0xFFD93D, false, "MÁS CADENCIA Y DISPAROS A LA VEZ"),
    TRIPLE("DISPARO TRIPLE", 8.0, "pu_triple", 0xFF4FD8, false, "ABANICO DE 3 PROYECTILES"),
    LIFE("REPARACIÓN", 0.0, "pu_life", 0xFF5C7A, false, "+1 VIDA (MÁX. 2 POR SECTOR)"),
    BOMB("BOMBA", 0.0, "pu_bomb", 0xFF8A2B, true, "+1 CARGA (MÁX. 3): ÁREA, LIMPIA DISPAROS Y AYUDA A TODOS"),
    CHARGE("DISPARO CARGADO", 20.0, "pu_charge", 0x4DE1FF, false, "MANTÉN LA TECLA Y SUELTA: ATRAVIESA ENEMIGOS"),
    DASH("ESQUIVA", 25.0, "pu_dash", 0x9B5CFF, false, "IMPULSO CON RECARGA: INVULNERABLE UN INSTANTE"),
    TEAM("ESCUDO DE EQUIPO", 0.0, "pu_team", 0x39FF88, true, "SOLO 2 JUGADORES: PROTEGE O REANIMA AL COMPAÑERO");

    private final String label; private final double duration; private final String sprite; private final int rgb;
    private final boolean team; private final String help;
    PowerUpType(String label, double duration, String sprite, int rgb, boolean team, String help) {
        this.label = label; this.duration = duration; this.sprite = sprite; this.rgb = rgb; this.team = team; this.help = help;
    }
    public String getLabel() { return label; }
    /** Duración en segundos; 0 si el efecto es instantáneo (reparación, bomba, escudo de equipo). */
    public double getDuration() { return duration; }
    public boolean isTimed() { return duration > 0; }
    public String getSpritePath() { return "/images/" + sprite + ".png"; }
    public int getRgb() { return rgb; }
    /** true si el poder afecta a todo el equipo/campo; false si solo al jugador que lo recoge. */
    public boolean isTeamWide() { return team; }
    public String getHelp() { return help; }
    /** Primer sector en el que puede soltarse (los poderes avanzados llegan con los sectores difíciles). */
    public int minSector() { return switch (this) { case CHARGE, DASH, TEAM -> 2; default -> 1; }; }
}

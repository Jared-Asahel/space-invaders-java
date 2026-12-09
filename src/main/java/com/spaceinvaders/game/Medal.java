package com.spaceinvaders.game;

/** Medallas de sector: se ganan según el desempeño y se conservan en el registro entre partidas. */
public enum Medal {
    FRANCOTIRADOR("FRANCOTIRADOR", "PRECISIÓN ≥ 75 % EN EL SECTOR"),
    RELAMPAGO("RELÁMPAGO", "SECTOR COMPLETADO EN MENOS DEL 80 % DEL TIEMPO DE REFERENCIA"),
    INTACTO("INTACTO", "SECTOR SIN PERDER NINGUNA VIDA"),
    MISIONERO("MISIONERO", "TODOS LOS OBJETIVOS ALTERNATIVOS CUMPLIDOS (SATÉLITE A SALVO)"),
    CAMPEON("CAMPEÓN", "CAMPAÑA COMPLETADA: LEVIATÁN DERROTADO"),
    VETERANO("VETERANO", "SUPERAR EL SECTOR 8 EN EL MODO INFINITO");

    private final String label, description;
    Medal(String label, String description) { this.label = label; this.description = description; }
    public String getLabel() { return label; }
    public String getDescription() { return description; }
}

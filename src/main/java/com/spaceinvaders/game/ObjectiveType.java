package com.spaceinvaders.game;

/** Objetivo de una oleada. Las oleadas 1, 3 y 5 de cada sector eliminan enemigos; las pares usan objetivos alternativos. */
public enum ObjectiveType {
    ELIMINATE("ELIMINA A TODOS LOS ENEMIGOS", "ELIMINAR"),
    SURVIVE("SOBREVIVE HASTA QUE LLEGUE EL REFUERZO", "SUPERVIVENCIA"),
    SATELLITE("PROTEGE EL SATÉLITE Y DESPEJA LA OLEADA", "SATÉLITE"),
    GENERATORS("DESTRUYE LOS GENERADORES: LA SOBRECARGA ELIMINA A LA FLOTA", "GENERADORES");

    private final String description, shortName;
    ObjectiveType(String description, String shortName) { this.description = description; this.shortName = shortName; }
    public String getDescription() { return description; }
    public String getShortName() { return shortName; }
}

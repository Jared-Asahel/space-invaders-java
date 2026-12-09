package com.spaceinvaders.exceptions;

/**
 * Excepción COMPROBADA: el nombre del jugador no cumple las reglas del juego
 * (vacío, demasiado corto/largo o con caracteres no permitidos).
 * Al ser comprobada, el compilador obliga a la GUI a mostrar un mensaje al usuario.
 */
public class InvalidPlayerNameException extends Exception {
    private static final long serialVersionUID = 1L;
    private final String rejectedName;

    public InvalidPlayerNameException(String message, String rejectedName) {
        super(message);
        this.rejectedName = rejectedName;
    }

    /** @return el texto original que fue rechazado (puede ser null) */
    public String getRejectedName() { return rejectedName; }
}

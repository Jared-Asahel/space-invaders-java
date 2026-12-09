package com.spaceinvaders.exceptions;

/**
 * Excepción NO COMPROBADA (RuntimeException): se lanza cuando se intenta establecer
 * una configuración imposible (volumen fuera de rango, dificultad nula, nivel menor a 1...).
 * Representa un error de programación o un dato corrupto, no un fallo recuperable del usuario.
 */
public class InvalidGameConfigurationException extends RuntimeException {
    private static final long serialVersionUID = 1L;

    public InvalidGameConfigurationException(String message) { super(message); }
    public InvalidGameConfigurationException(String message, Throwable cause) { super(message, cause); }
}

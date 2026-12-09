package com.spaceinvaders.exceptions;

/**
 * Excepción COMPROBADA: fallo al leer o escribir los datos persistentes
 * (récords, configuración). Encapsula la causa original (IOException, etc.).
 */
public class ScorePersistenceException extends Exception {
    private static final long serialVersionUID = 1L;

    public ScorePersistenceException(String message) { super(message); }
    public ScorePersistenceException(String message, Throwable cause) { super(message, cause); }
}

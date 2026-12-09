package com.spaceinvaders.exceptions;

/**
 * Especialización de {@link ScorePersistenceException}: el archivo existe pero está dañado,
 * no tiene el formato esperado o pertenece a una versión incompatible del juego.
 */
public class CorruptedDataException extends ScorePersistenceException {
    private static final long serialVersionUID = 1L;

    public CorruptedDataException(String message) { super(message); }
    public CorruptedDataException(String message, Throwable cause) { super(message, cause); }
}

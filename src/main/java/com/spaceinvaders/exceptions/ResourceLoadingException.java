package com.spaceinvaders.exceptions;

/**
 * Excepción COMPROBADA: no se pudo cargar un recurso gráfico, de sonido o de fuente.
 * El juego la captura y continúa con un recurso sustituto, por lo que nunca se bloquea.
 */
public class ResourceLoadingException extends Exception {
    private static final long serialVersionUID = 1L;
    private final String resourcePath;

    public ResourceLoadingException(String message, String resourcePath) {
        super(message);
        this.resourcePath = resourcePath;
    }
    public ResourceLoadingException(String message, String resourcePath, Throwable cause) {
        super(message, cause);
        this.resourcePath = resourcePath;
    }

    public String getResourcePath() { return resourcePath; }
}

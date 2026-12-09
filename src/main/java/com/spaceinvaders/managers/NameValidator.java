package com.spaceinvaders.managers;

import com.spaceinvaders.config.GameConfig;
import com.spaceinvaders.exceptions.InvalidPlayerNameException;
import java.util.Locale;

/** Valida y normaliza nombres de jugador. Lanza {@link InvalidPlayerNameException} con mensajes comprensibles. */
public final class NameValidator {
    private NameValidator() { }

    /**
     * @param raw texto escrito por el usuario
     * @return nombre normalizado (sin espacios sobrantes y en mayúsculas)
     * @throws InvalidPlayerNameException si está vacío, es muy corto/largo o contiene símbolos no permitidos
     */
    public static String validate(String raw) throws InvalidPlayerNameException {
        if (raw == null || raw.isBlank()) {
            throw new InvalidPlayerNameException("El nombre no puede estar vacío.", raw);
        }
        String name = raw.trim().replaceAll("\\s+", " ");
        if (name.length() < GameConfig.MIN_NAME) {
            throw new InvalidPlayerNameException("El nombre debe tener al menos " + GameConfig.MIN_NAME + " caracteres.", raw);
        }
        if (name.length() > GameConfig.MAX_NAME) {
            throw new InvalidPlayerNameException("El nombre no puede superar " + GameConfig.MAX_NAME + " caracteres.", raw);
        }
        for (char c : name.toCharArray()) {
            if (!(Character.isLetterOrDigit(c) || c == ' ' || c == '_' || c == '-')) {
                throw new InvalidPlayerNameException("Carácter no permitido: '" + c + "'. Usa letras, números, espacio, _ o -.", raw);
            }
        }
        return name.toUpperCase(Locale.ROOT);
    }
}

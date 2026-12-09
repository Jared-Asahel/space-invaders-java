package com.spaceinvaders.persistence;

import com.spaceinvaders.config.GameConfig;
import java.io.IOException;
import java.nio.file.*;
import java.util.logging.Logger;

/**
 * Decide dónde se guarda el archivo de datos SIN rutas absolutas del equipo del autor:
 * primero la carpeta {@code data/} junto al proyecto (directorio de trabajo); si no es
 * escribible, la carpeta {@code .spaceinvaders-cu2} del usuario.
 */
public final class DataLocator {
    private static final Logger LOG = Logger.getLogger(DataLocator.class.getName());
    private DataLocator() { }

    public static Path resolveDataFile() {
        Path primary = Paths.get(System.getProperty("spaceinvaders.data", "data"));
        if (isUsable(primary)) return primary.resolve(GameConfig.DATA_FILE);
        Path fallback = Paths.get(System.getProperty("user.home", "."), ".spaceinvaders-cu2");
        LOG.warning("Carpeta 'data' no escribible; se usará " + fallback);
        isUsable(fallback);
        return fallback.resolve(GameConfig.DATA_FILE);
    }

    private static boolean isUsable(Path dir) {
        try {
            Files.createDirectories(dir);
            return Files.isWritable(dir);
        } catch (IOException | SecurityException e) {
            return false;
        }
    }
}

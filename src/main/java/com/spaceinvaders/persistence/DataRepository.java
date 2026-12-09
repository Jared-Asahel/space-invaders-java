package com.spaceinvaders.persistence;

import com.spaceinvaders.exceptions.CorruptedDataException;
import com.spaceinvaders.exceptions.ScorePersistenceException;

import java.io.*;
import java.nio.file.*;
import java.util.logging.Level;
import java.util.logging.Logger;

/**
 * Repositorio de persistencia basado en SERIALIZACIÓN de objetos Java.
 *
 * <ul>
 *   <li>{@link #save(GameData)} escribe con {@code ObjectOutputStream(FileOutputStream)} en un
 *       archivo temporal y lo mueve al definitivo (escritura atómica); el bloque
 *       {@code finally} garantiza que el temporal nunca quede huérfano.</li>
 *   <li>{@link #loadStrict()} lee con {@code ObjectInputStream(FileInputStream)} y traduce cualquier
 *       problema (archivo inexistente, dañado o incompatible) a una excepción propia.</li>
 *   <li>{@link #load()} nunca lanza excepciones: si algo falla devuelve datos por defecto y guarda
 *       un aviso legible en {@link #getLastWarning()}.</li>
 * </ul>
 */
public class DataRepository {
    private static final Logger LOG = Logger.getLogger(DataRepository.class.getName());

    private final Path file;
    private String lastWarning;

    public DataRepository(Path file) { this.file = file; }

    public Path getFile() { return file; }
    /** @return mensaje del último problema detectado al cargar, o null si todo fue bien */
    public String getLastWarning() { return lastWarning; }

    /**
     * Lectura estricta.
     * @throws ScorePersistenceException si el archivo no existe o no puede leerse
     * @throws CorruptedDataException si está dañado o es de una versión incompatible
     */
    public GameData loadStrict() throws ScorePersistenceException {
        if (!Files.exists(file)) throw new ScorePersistenceException("No existe el archivo de datos: " + file);
        try (ObjectInputStream in = new ObjectInputStream(new BufferedInputStream(new FileInputStream(file.toFile())))) {
            Object o = in.readObject();
            if (!(o instanceof GameData data)) throw new CorruptedDataException("El archivo no contiene datos del juego.");
            if (data.getFormatVersion() != GameData.FORMAT_VERSION) {
                throw new CorruptedDataException("Versión de datos incompatible (" + data.getFormatVersion() + ").");
            }
            return data;
        } catch (InvalidClassException | StreamCorruptedException | ClassNotFoundException | EOFException e) {
            throw new CorruptedDataException("El archivo de datos está dañado o es incompatible.", e);
        } catch (ClassCastException | OptionalDataException e) {
            throw new CorruptedDataException("El contenido del archivo de datos no es válido.", e);
        } catch (IOException e) {
            throw new ScorePersistenceException("No se pudo leer el archivo de datos: " + e.getMessage(), e);
        }
    }

    /**
     * Lectura tolerante a fallos: SIEMPRE devuelve un objeto utilizable.
     * Si el archivo está dañado lo aparta (.corrupt) para no perder la evidencia.
     */
    public GameData load() {
        lastWarning = null;
        GameData data;
        try {
            data = loadStrict();
            if (data.sanitize()) lastWarning = "Algunos datos guardados eran inválidos y se corrigieron.";
        } catch (CorruptedDataException e) {
            LOG.log(Level.WARNING, "Datos dañados: {0}", e.getMessage());
            lastWarning = "Los datos guardados estaban dañados; se restauraron los valores predeterminados.";
            quarantine();
            data = new GameData();
        } catch (ScorePersistenceException e) {
            // Primer arranque (sin archivo) o error de lectura: se usan valores por defecto
            if (Files.exists(file)) lastWarning = "No se pudo leer el archivo de datos: " + e.getMessage();
            data = new GameData();
        } finally {
            LOG.fine("Carga de datos finalizada: " + file);
        }
        return data;
    }

    /**
     * Guarda los datos de forma atómica.
     * @throws ScorePersistenceException si no se puede escribir (disco lleno, sin permisos, etc.)
     */
    public void save(GameData data) throws ScorePersistenceException {
        Path tmp = file.resolveSibling(file.getFileName() + ".tmp");
        try {
            Path parent = file.toAbsolutePath().getParent();
            if (parent != null) Files.createDirectories(parent);
            try (ObjectOutputStream out = new ObjectOutputStream(new BufferedOutputStream(new FileOutputStream(tmp.toFile())))) {
                out.writeObject(data);
            }
            try {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            } catch (AtomicMoveNotSupportedException ex) {
                Files.move(tmp, file, StandardCopyOption.REPLACE_EXISTING);
            }
        } catch (IOException | SecurityException e) {
            throw new ScorePersistenceException("No se pudieron guardar los datos en " + file + ": " + e.getMessage(), e);
        } finally {
            try { Files.deleteIfExists(tmp); } catch (IOException ignored) { /* limpieza best-effort */ }
        }
    }

    private void quarantine() {
        try {
            Files.move(file, file.resolveSibling(file.getFileName() + ".corrupt"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            LOG.log(Level.WARNING, "No se pudo apartar el archivo dañado", e);
        }
    }
}

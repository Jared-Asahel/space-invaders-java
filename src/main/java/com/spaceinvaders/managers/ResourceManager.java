package com.spaceinvaders.managers;

import com.spaceinvaders.exceptions.ResourceLoadingException;

import javax.imageio.ImageIO;
import java.awt.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.nio.file.*;
import java.util.*;
import java.util.List;
import java.util.logging.Logger;

/**
 * Carga imágenes, fuentes y audio desde el classpath (carpeta {@code resources/}) con un
 * respaldo al sistema de archivos relativo. Si un recurso falta, el juego sigue funcionando:
 * {@link #getImage(String)} devuelve una imagen sustituta y {@link #getFont(float)} una fuente del sistema.
 */
public class ResourceManager {
    private static final Logger LOG = Logger.getLogger(ResourceManager.class.getName());
    public static final String FONT_PATH = "/fonts/DejaVuSansMono-Bold.ttf";

    private final Map<String, BufferedImage> images = new HashMap<>();
    private final List<String> missing = new ArrayList<>();
    private Font baseFont;
    private int loadAttempts;

    /** Abre un recurso. @throws ResourceLoadingException si no existe en classpath ni en ./resources */
    public InputStream open(String path) throws ResourceLoadingException {
        InputStream in = ResourceManager.class.getResourceAsStream(path);
        if (in != null) return in;
        Path alt = Paths.get("resources" + path);
        try {
            if (Files.isReadable(alt)) return Files.newInputStream(alt);
        } catch (IOException | SecurityException e) {
            throw new ResourceLoadingException("No se pudo abrir el recurso " + path, path, e);
        }
        throw new ResourceLoadingException("Recurso no encontrado: " + path, path);
    }

    /** Lee todo el recurso en memoria (útil para crear varios Clip de un mismo sonido). */
    public byte[] readBytes(String path) throws ResourceLoadingException {
        try (InputStream in = open(path)) {
            return in.readAllBytes();
        } catch (IOException e) {
            throw new ResourceLoadingException("Error leyendo el recurso " + path, path, e);
        }
    }

    /** Carga una imagen (con caché). @throws ResourceLoadingException si falta o no es una imagen válida */
    public BufferedImage loadImage(String path) throws ResourceLoadingException {
        BufferedImage cached = images.get(path);
        if (cached != null) return cached;
        InputStream in = null;
        try {
            loadAttempts++;
            in = open(path);
            BufferedImage img = ImageIO.read(in);
            if (img == null) throw new ResourceLoadingException("Formato de imagen no válido: " + path, path);
            images.put(path, img);
            return img;
        } catch (IOException e) {
            throw new ResourceLoadingException("Error leyendo la imagen " + path, path, e);
        } finally {
            // Se cierra aquí (no con try-with-resources) porque 'in' se asigna dentro del try tras contabilizar el intento
            if (in != null) try { in.close(); } catch (IOException ignored) { /* nada más que hacer */ }
        }
    }

    /** Versión tolerante: nunca lanza excepción; ante un fallo devuelve un cuadro magenta/negro. */
    public BufferedImage getImage(String path) {
        try {
            return loadImage(path);
        } catch (ResourceLoadingException e) {
            if (!missing.contains(path)) { missing.add(path); LOG.warning(e.getMessage() + " (se usa imagen sustituta)"); }
            BufferedImage ph = placeholder();
            images.put(path, ph);
            return ph;
        }
    }

    private BufferedImage placeholder() {
        BufferedImage img = new BufferedImage(24, 24, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = img.createGraphics();
        g.setColor(Color.MAGENTA); g.fillRect(0, 0, 24, 24);
        g.setColor(Color.BLACK); g.fillRect(0, 0, 12, 12); g.fillRect(12, 12, 12, 12);
        g.dispose();
        return img;
    }

    /** Fuente arcade del proyecto; si no se puede cargar se usa la monoespaciada del sistema. */
    public Font getFont(float size) {
        if (baseFont == null) {
            try (InputStream in = open(FONT_PATH)) {
                baseFont = Font.createFont(Font.TRUETYPE_FONT, in);
            } catch (ResourceLoadingException | IOException | FontFormatException e) {
                LOG.warning("No se pudo cargar la fuente personalizada (" + e.getMessage() + "); se usa Monospaced.");
                baseFont = new Font(Font.MONOSPACED, Font.BOLD, 12);
            }
        }
        return baseFont.deriveFont(Font.BOLD, size);
    }

    public List<String> getMissingResources() { return Collections.unmodifiableList(missing); }
    public int getLoadAttempts() { return loadAttempts; }
}

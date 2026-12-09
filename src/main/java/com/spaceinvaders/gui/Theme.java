package com.spaceinvaders.gui;

import com.spaceinvaders.managers.ResourceManager;

import javax.swing.*;
import javax.swing.plaf.ColorUIResource;
import java.awt.*;

/** Identidad visual arcade: paleta neón, tipografía y utilidades de dibujo con efecto de brillo. */
public final class Theme {
    private Theme() { }

    public static final Color BG = new Color(0x05051A);
    public static final Color PANEL = new Color(0x0B0B2E);
    public static final Color GREEN = new Color(0x39FF88);
    public static final Color CYAN = new Color(0x4DE1FF);
    public static final Color PINK = new Color(0xFF4FD8);
    public static final Color YELLOW = new Color(0xFFD93D);
    public static final Color RED = new Color(0xFF3B5C);
    public static final Color TEXT = new Color(0xE8ECFF);
    public static final Color DIM = new Color(0x8A93C9);
    public static final Color ORANGE = new Color(0xFF8A2B);
    public static final Color BLUE = new Color(0x4D8DFF);
    public static final Color VIOLET = new Color(0x9B5CFF);
    public static final Color P1 = new Color(0x2BD9FF);     // color de la nave del jugador 1
    public static final Color P2 = new Color(0xFF4FD8);     // color de la nave del jugador 2

    private static ResourceManager resources;

    public static void init(ResourceManager rm) { resources = rm; }

    public static Font font(float size) {
        return resources != null ? resources.getFont(size) : new Font(Font.MONOSPACED, Font.BOLD, Math.round(size));
    }

    /** Lookup & feel multiplataforma (Metal) con colores oscuros, para que se vea igual en macOS y Windows. */
    public static void installLookAndFeel() {
        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception e) {
            // Si falla se mantiene el aspecto por defecto del sistema
        }
        ColorUIResource bg = new ColorUIResource(PANEL), fg = new ColorUIResource(TEXT);
        for (String k : new String[]{"OptionPane.background", "Panel.background", "MenuBar.background", "Menu.background",
                "MenuItem.background", "PopupMenu.background", "ComboBox.background", "TextField.background", "List.background",
                "CheckBox.background", "Table.background", "Slider.background"}) UIManager.put(k, bg);
        for (String k : new String[]{"OptionPane.messageForeground", "OptionPane.foreground", "Label.foreground", "MenuBar.foreground",
                "Menu.foreground", "MenuItem.foreground", "ComboBox.foreground", "TextField.foreground", "List.foreground",
                "CheckBox.foreground", "Table.foreground", "Button.foreground"}) UIManager.put(k, fg);
        Color sel = new Color(0x1E2A6B);
        UIManager.put("Menu.selectionBackground", new ColorUIResource(sel));
        UIManager.put("MenuItem.selectionBackground", new ColorUIResource(sel));
        UIManager.put("MenuItem.selectionForeground", new ColorUIResource(GREEN));
        UIManager.put("Menu.selectionForeground", new ColorUIResource(GREEN));
        UIManager.put("MenuItem.acceleratorForeground", new ColorUIResource(DIM));
        UIManager.put("MenuItem.acceleratorSelectionForeground", new ColorUIResource(GREEN));
        UIManager.put("MenuItem.disabledForeground", new ColorUIResource(new Color(0x56608F)));
        UIManager.put("Menu.disabledForeground", new ColorUIResource(new Color(0x56608F)));
        UIManager.put("PopupMenu.border", BorderFactory.createLineBorder(CYAN, 1));
        UIManager.put("TextField.caretForeground", new ColorUIResource(GREEN));
        UIManager.put("TextField.selectionBackground", new ColorUIResource(sel));
        UIManager.put("TextField.selectionForeground", new ColorUIResource(Color.WHITE));
        UIManager.put("ScrollBar.thumb", new ColorUIResource(sel));
        UIManager.put("ScrollBar.thumbShadow", new ColorUIResource(CYAN));
        UIManager.put("ScrollBar.thumbHighlight", new ColorUIResource(CYAN));
        UIManager.put("ScrollBar.track", new ColorUIResource(PANEL));
        UIManager.put("ScrollBar.background", new ColorUIResource(PANEL));
        UIManager.put("ToolTip.background", new ColorUIResource(PANEL));
        UIManager.put("ToolTip.foreground", new ColorUIResource(TEXT));
        UIManager.put("OptionPane.buttonFont", font(13f));
        UIManager.put("OptionPane.messageFont", font(13f));
        UIManager.put("Button.background", new ColorUIResource(sel));
    }

    /** Dibuja una tecla (keycap) y devuelve su ancho. Se usa en instrucciones y en la selección de modo. */
    public static int keyCap(Graphics2D g, String label, int x, int y, Color accent) {
        Font f = font(13f);
        g.setFont(f);
        int w = Math.max(28, g.getFontMetrics().stringWidth(label) + 16);
        g.setColor(alpha(accent, 40)); g.fillRoundRect(x, y, w, 28, 8, 8);
        g.setColor(accent); g.setStroke(new BasicStroke(2f)); g.drawRoundRect(x, y, w, 28, 8, 8);
        g.setColor(TEXT);
        g.drawString(label, x + (w - g.getFontMetrics().stringWidth(label)) / 2, y + 19);
        return w;
    }

    public static void hints(Graphics2D g) {
        g.setRenderingHint(RenderingHints.KEY_ANTIALIASING, RenderingHints.VALUE_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_NEAREST_NEIGHBOR);
    }

    public static Color alpha(Color c, int a) { return new Color(c.getRed(), c.getGreen(), c.getBlue(), Math.max(0, Math.min(255, a))); }

    /** Texto centrado en {@code cx} con halo luminoso. */
    public static void glowText(Graphics2D g, String text, int cx, int baseline, Font f, Color c) {
        g.setFont(f);
        int x = cx - g.getFontMetrics().stringWidth(text) / 2;
        for (int r = 5; r >= 1; r--) {
            g.setColor(alpha(c, 16));
            for (int dx = -r; dx <= r; dx += r) for (int dy = -r; dy <= r; dy += r) g.drawString(text, x + dx, baseline + dy);
        }
        g.setColor(c);
        g.drawString(text, x, baseline);
    }

    public static void text(Graphics2D g, String text, int x, int baseline, Font f, Color c) {
        g.setFont(f); g.setColor(c); g.drawString(text, x, baseline);
    }

    public static void textRight(Graphics2D g, String text, int right, int baseline, Font f, Color c) {
        g.setFont(f); g.setColor(c);
        g.drawString(text, right - g.getFontMetrics().stringWidth(text), baseline);
    }

    public static void textCenter(Graphics2D g, String text, int cx, int baseline, Font f, Color c) {
        g.setFont(f); g.setColor(c);
        g.drawString(text, cx - g.getFontMetrics().stringWidth(text) / 2, baseline);
    }

    public static Color mix(Color a, Color b, double t) {
        return new Color((int) (a.getRed() + (b.getRed() - a.getRed()) * t), (int) (a.getGreen() + (b.getGreen() - a.getGreen()) * t),
                (int) (a.getBlue() + (b.getBlue() - a.getBlue()) * t));
    }
}

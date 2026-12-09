package com.spaceinvaders.gui;

import com.spaceinvaders.audio.SoundEffect;
import com.spaceinvaders.config.Difficulty;
import com.spaceinvaders.config.GameConfig;
import com.spaceinvaders.config.GameSettings;
import com.spaceinvaders.exceptions.InvalidGameConfigurationException;
import com.spaceinvaders.exceptions.InvalidPlayerNameException;
import com.spaceinvaders.exceptions.ScorePersistenceException;
import com.spaceinvaders.managers.AppContext;

import javax.swing.*;
import java.awt.*;

/**
 * Opciones: efectos y música (activables y con volumen independiente), dificultad y nombre del jugador.
 * Los cambios de audio se escuchan al momento como vista previa, pero sólo se guardan en disco con GUARDAR;
 * si el usuario sale sin guardar, el audio vuelve a la configuración persistida.
 */
public class OptionsPanel extends MenuScreen {
    private final ArcadeToggle sfxToggle = new ArcadeToggle(true);
    private final ArcadeToggle musicToggle = new ArcadeToggle(true);
    private final ArcadeSlider sfxVolume = new ArcadeSlider(80, Theme.CYAN);
    private final ArcadeSlider musicVolume = new ArcadeSlider(60, Theme.PINK);
    private final JLabel sfxValue = label("80%", Theme.CYAN, 15f);
    private final JLabel musicValue = label("60%", Theme.PINK, 15f);
    private final ArcadeSelector<Difficulty> difficulty = new ArcadeSelector<>(Difficulty.values(), Difficulty.NORMAL, Theme.YELLOW);
    private final JTextField name = new JTextField(14);
    private final JLabel message = label(" ", Theme.GREEN, 15f);
    private Navigator.Screen backTarget = Navigator.Screen.MENU;

    public OptionsPanel(AppContext ctx, Navigator nav) {
        super(ctx, nav);
        setLayout(new BorderLayout());
        name.setFont(Theme.font(16f));
        name.setBackground(new Color(0x0B0B2E)); name.setForeground(Theme.TEXT); name.setCaretColor(Theme.GREEN);
        name.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createLineBorder(Theme.CYAN, 2), BorderFactory.createEmptyBorder(4, 8, 4, 8)));
        sfxToggle.addItemListener(e -> { sfxVolume.setEnabled(sfxToggle.isSelected()); preview(); });
        musicToggle.addItemListener(e -> { musicVolume.setEnabled(musicToggle.isSelected()); preview(); });
        sfxVolume.addChangeListener(e -> { sfxValue.setText(sfxVolume.getValue() + "%"); preview(); });
        musicVolume.addChangeListener(e -> { musicValue.setText(musicVolume.getValue() + "%"); preview(); });

        JPanel form = new JPanel(new GridBagLayout());
        form.setOpaque(false);
        GridBagConstraints c = new GridBagConstraints();
        c.insets = new Insets(15, 12, 15, 12); c.anchor = GridBagConstraints.WEST;
        addRow(form, c, 0, label("EFECTOS", Theme.YELLOW, 18f), sfxToggle, sfxVolume, sfxValue);
        addRow(form, c, 1, label("MÚSICA", Theme.YELLOW, 18f), musicToggle, musicVolume, musicValue);
        c.gridy = 2; c.gridx = 0; c.gridwidth = 1; form.add(label("DIFICULTAD", Theme.YELLOW, 18f), c);
        c.gridx = 1; c.gridwidth = 3; form.add(difficulty, c);
        c.gridy = 3; c.gridx = 0; c.gridwidth = 1; form.add(label("NOMBRE", Theme.YELLOW, 18f), c);
        c.gridx = 1; c.gridwidth = 3; form.add(name, c);
        c.gridy = 4; c.gridx = 0; c.gridwidth = 4; c.anchor = GridBagConstraints.CENTER;
        form.add(label("LA DIFICULTAD SE APLICA A LA PRÓXIMA PARTIDA", Theme.DIM, 12f), c);
        message.setPreferredSize(new Dimension(640, 24));
        message.setHorizontalAlignment(SwingConstants.CENTER);
        c.gridy = 5; form.add(message, c);

        JPanel center = new JPanel(new FlowLayout(FlowLayout.CENTER));
        center.setOpaque(false);
        center.setBorder(BorderFactory.createEmptyBorder(128, 0, 0, 0));
        center.add(form);
        add(center, BorderLayout.CENTER);

        JPanel south = new JPanel(new FlowLayout(FlowLayout.CENTER, 14, 0));
        south.setOpaque(false);
        south.setBorder(BorderFactory.createEmptyBorder(0, 0, 28, 0));
        south.add(smallButton("GUARDAR", Theme.GREEN, 190, this::save));
        south.add(smallButton("PROBAR SONIDO", Theme.PINK, 240, this::testSound));
        south.add(smallButton("VOLVER", Theme.CYAN, 190, this::leave));
        add(south, BorderLayout.SOUTH);
    }

    private static void addRow(JPanel p, GridBagConstraints c, int row, JComponent l, JComponent toggle, JComponent slider, JComponent value) {
        c.gridy = row; c.gridwidth = 1; c.anchor = GridBagConstraints.WEST;
        c.gridx = 0; p.add(l, c);
        c.gridx = 1; p.add(toggle, c);
        c.gridx = 2; p.add(slider, c);
        c.gridx = 3; p.add(value, c);
    }

    private static JLabel label(String t, Color col, float size) {
        JLabel l = new JLabel(t); l.setFont(Theme.font(size)); l.setForeground(col); return l;
    }

    /** Indica a qué pantalla se vuelve (Menú o Pausa según desde dónde se abrieron las opciones). */
    public void setBackTarget(Navigator.Screen target) { this.backTarget = target; }

    @Override public void onShow() {
        super.onShow();
        GameSettings s = ctx.scores().getSettings();
        sfxToggle.setSelected(s.isSoundEnabled()); musicToggle.setSelected(s.isMusicEnabled());
        sfxVolume.setValue(s.getEffectsVolume()); musicVolume.setValue(s.getMusicVolume());
        sfxVolume.setEnabled(s.isSoundEnabled()); musicVolume.setEnabled(s.isMusicEnabled());
        difficulty.setSelectedItem(s.getDifficulty());
        name.setText(ctx.scores().getPlayerName());
        showMessage(" ", Theme.GREEN);
    }

    @Override public void onHide() { super.onHide(); revertAudio(); }

    private void showMessage(String text, Color color) { message.setText(text); message.setForeground(color); }

    /** Configuración que reflejan los controles ahora mismo (puede lanzar InvalidGameConfigurationException). */
    private GameSettings fromControls() {
        GameSettings s = ctx.scores().getSettings().copy();
        s.setSoundEnabled(sfxToggle.isSelected());
        s.setMusicEnabled(musicToggle.isSelected());
        s.setVolume(sfxVolume.getValue());
        s.setMusicVolume(musicVolume.getValue());
        s.setDifficulty(difficulty.getSelectedItem());
        return s;
    }

    /** Aplica el audio de los controles sin guardar (vista previa inmediata). */
    private void preview() {
        try {
            applyAudio(fromControls());
        } catch (InvalidGameConfigurationException e) {
            showMessage(e.getMessage(), Theme.RED);
        }
    }

    /** Valida y persiste. Cada tipo de excepción produce un mensaje distinto y comprensible. */
    private void save() {
        try {
            GameSettings s = fromControls();                        // puede lanzar InvalidGameConfigurationException
            ctx.scores().updateSettings(s, name.getText());         // valida el nombre y escribe en disco
            applyAudio(ctx.scores().getSettings());
            showMessage("CONFIGURACIÓN GUARDADA", Theme.GREEN);
        } catch (InvalidPlayerNameException e) {
            showMessage(e.getMessage(), Theme.RED);
            name.requestFocusInWindow();
        } catch (InvalidGameConfigurationException e) {
            showMessage("Configuración inválida: " + e.getMessage(), Theme.RED);
        } catch (ScorePersistenceException e) {
            applyAudio(ctx.scores().getSettings());
            showMessage("Se aplicó, pero no se pudo guardar en disco.", new Color(0xFF9A3C));
            nav.showError("Error al guardar", e.getMessage());
        }
    }

    private void testSound() {
        try {
            applyAudio(fromControls());
            ctx.sound().play(SoundEffect.SHOOT);
            Timer t = new Timer(250, e -> ctx.sound().play(SoundEffect.EXPLOSION));
            t.setRepeats(false); t.start();
            Timer t2 = new Timer(600, e -> ctx.sound().play(SoundEffect.POWERUP));
            t2.setRepeats(false); t2.start();
            showMessage(ctx.sound().isAudioAvailable() ? "PRUEBA DE SONIDO (SIN GUARDAR)" : "AUDIO NO DISPONIBLE EN ESTE EQUIPO", Theme.CYAN);
        } catch (InvalidGameConfigurationException e) {
            showMessage(e.getMessage(), Theme.RED);
        }
    }

    private void applyAudio(GameSettings s) {
        ctx.sound().applySettings(s);
        if (s.isMusicEnabled()) ctx.sound().startMusic();
    }

    private void revertAudio() { applyAudio(ctx.scores().getSettings()); }

    private void leave() { nav.goTo(backTarget); }

    @Override protected void paintScene(Graphics2D g, int w, int h) {
        Theme.glowText(g, "OPCIONES", w / 2, 84, Theme.font(46f), Theme.PINK);
        Theme.textCenter(g, "NOMBRE: " + GameConfig.MIN_NAME + " A " + GameConfig.MAX_NAME + " CARACTERES (LETRAS, NÚMEROS, _ -)", w / 2, 634, Theme.font(11f), Theme.DIM);
    }
}

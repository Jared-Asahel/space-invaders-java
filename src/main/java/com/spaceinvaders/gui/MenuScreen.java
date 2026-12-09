package com.spaceinvaders.gui;

import com.spaceinvaders.audio.SoundEffect;
import com.spaceinvaders.managers.AppContext;

import java.awt.Color;

/** Base de las pantallas con botones: guarda el contexto/navegación y crea botones con sonido de clic. */
public abstract class MenuScreen extends BackgroundPanel {
    protected final AppContext ctx;
    protected final Navigator nav;

    protected MenuScreen(AppContext ctx, Navigator nav) { this.ctx = ctx; this.nav = nav; }

    protected ArcadeButton button(String text, Color accent, Runnable action) {
        return wire(new ArcadeButton(text, accent), action);
    }

    protected ArcadeButton bigButton(String text, Color accent, Runnable action) {
        return wire(new ArcadeButton(text, accent, 300, 46, 19f), action);
    }

    protected ArcadeButton smallButton(String text, Color accent, int width, Runnable action) {
        return wire(new ArcadeButton(text, accent, width, 42, 16f), action);
    }

    private ArcadeButton wire(ArcadeButton b, Runnable action) {
        b.addActionListener(e -> { ctx.sound().play(SoundEffect.CLICK); action.run(); });   // ActionListener
        return b;
    }
}

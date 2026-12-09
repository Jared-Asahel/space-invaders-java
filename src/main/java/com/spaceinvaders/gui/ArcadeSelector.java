package com.spaceinvaders.gui;

import javax.swing.*;
import java.awt.*;
import java.util.function.Consumer;

/** Selector cíclico ◄ valor ► (sustituye a JComboBox, cuya apariencia depende del Look and Feel). */
public class ArcadeSelector<T> extends JPanel {
    private final T[] items;
    private int index;
    private final JLabel label = new JLabel("", SwingConstants.CENTER);
    private Consumer<T> onChange = v -> { };

    public ArcadeSelector(T[] items, T selected, Color accent) {
        this.items = items;
        setOpaque(false);
        setLayout(new BorderLayout(6, 0));
        label.setFont(Theme.font(18f));
        label.setForeground(accent);
        ArcadeButton prev = new ArcadeButton("◄", accent, 46, 38, 16f);
        ArcadeButton next = new ArcadeButton("►", accent, 46, 38, 16f);
        prev.addActionListener(e -> step(-1));
        next.addActionListener(e -> step(1));
        add(prev, BorderLayout.WEST); add(label, BorderLayout.CENTER); add(next, BorderLayout.EAST);
        setPreferredSize(new Dimension(260, 42));
        setSelectedItem(selected);
    }

    private void step(int d) {
        index = Math.floorMod(index + d, items.length);
        label.setText(String.valueOf(items[index]));
        onChange.accept(items[index]);
    }

    public T getSelectedItem() { return items[index]; }

    public void setSelectedItem(T item) {
        for (int i = 0; i < items.length; i++) if (items[i].equals(item)) index = i;
        label.setText(String.valueOf(items[index]));
    }

    public void setOnChange(Consumer<T> c) { this.onChange = c; }
}

package com.vindicators.slashblade;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.MultiLineEditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;

public final class BladeConfigScreen extends Screen {
    private final Screen parent;
    private final Path pools = VindicatorsSlashBlade.directory().resolve("blade_pool.json");
    private final Path groups = VindicatorsSlashBlade.directory().resolve("born_with_blade.json");
    private final String[] pages = {"general", "pools", "groups"};
    private final String[] drafts = {"", "", ""};
    private final String[] toggles = {"empty", "swap", "particles", "animation"};
    private final boolean[] values = {Config.PICKUP_BLADE_EMPTY_HANDED.get(), Config.REPLACE_WEAPON_WITH_BLADE.get(),
            Config.SHOW_ENDER_PARTICLES.get(), Config.USE_PLAYER_ANIMATOR.get()};
    private String radius = Config.BLADE_PICKUP_RADIUS.get().toString();
    private String chance = Config.BLADE_DROP_CHANCE.get().toString();
    private EditBox radiusBox, chanceBox;
    private MultiLineEditBox editor;
    private int page, left, span;
    private String error = "";
    private boolean readable;

    public BladeConfigScreen(Screen parent) {
        super(Component.literal("Vindicator's Slash Blade"));
        this.parent = parent;
        try {
            drafts[1] = Files.readString(pools);
            drafts[2] = Files.readString(groups);
            readable = true;
        } catch (IOException ex) {
            error = ex.getMessage();
        }
    }

    private Component label(String key) {
        return Component.translatable("vsb.ui." + key);
    }

    private Component toggle(int i) {
        return label(toggles[i]).copy().append("  ").append(Component.translatable(values[i] ? "options.on" : "options.off"));
    }

    private EditBox number(int x, int y, String text, String key) {
        EditBox box = addRenderableWidget(new EditBox(font, x, y, 58, 18, label(key)));
        box.setMaxLength(32);
        box.setValue(text);
        return box;
    }

    @Override
    protected void init() {
        span = Math.min(width - 24, 460);
        left = (width - span) / 2;
        for (int i = 0; i < pages.length; i++) {
            int index = i;
            addRenderableWidget(Button.builder(label(pages[i]), button -> {
                page = index;
                rebuildWidgets();
            }).bounds(left + i * span / pages.length, 29, span / pages.length - 2, 20).build()).active = page != i;
        }
        if (page == 0) {
            int half = span / 2;
            for (int i = 0; i < values.length; i++) {
                int index = i;
                addRenderableWidget(Button.builder(toggle(i), button -> {
                    values[index] = !values[index];
                    button.setMessage(toggle(index));
                }).bounds(left + i % 2 * half, 66 + i / 2 * 25, half - 3, 20).build());
            }
            radiusBox = number(left + half - 64, 122, radius, "radius");
            chanceBox = number(left + span - 64, 122, chance, "chance");
            radiusBox.setResponder(text -> radius = text);
            chanceBox.setResponder(text -> chance = text);
        } else {
            int index = page;
            editor = addRenderableWidget(new MultiLineEditBox(font, left, 68, span, height - 120,
                    Component.empty(), label(pages[page])));
            editor.setValue(drafts[index]);
            editor.setValueListener(text -> drafts[index] = text);
        }
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
                .bounds(width / 2 - 130, height - 26, 126, 20).build());
        addRenderableWidget(Button.builder(label("save"), b -> save())
                .bounds(width / 2 + 4, height - 26, 126, 20).build()).active = readable;
    }

    private double number(String text, double max, String key) {
        double value = Double.parseDouble(text.trim());
        if (!(value >= 0 && value <= max)) throw new IllegalArgumentException(label(key).getString());
        return value;
    }

    private static void write(Path file, String text) throws IOException {
        if (Files.readString(file).equals(text)) return;
        Path temp = Files.createTempFile(file.getParent(), "vsb-", ".tmp");
        try {
            Files.writeString(temp, text);
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private void save() {
        try {
            double distance = number(radius, 64, "radius");
            double drop = number(chance, 1, "chance");
            BladePools.validate(drafts[1], drafts[2]);
            write(pools, drafts[1]);
            write(groups, drafts[2]);
            Config.BLADE_PICKUP_RADIUS.set(distance);
            Config.BLADE_DROP_CHANCE.set(drop);
            Config.PICKUP_BLADE_EMPTY_HANDED.set(values[0]);
            Config.REPLACE_WEAPON_WITH_BLADE.set(values[1]);
            Config.SHOW_ENDER_PARTICLES.set(values[2]);
            Config.USE_PLAYER_ANIMATOR.set(values[3]);
            Config.SPEC.save();
            var server = minecraft.getSingleplayerServer();
            if (server != null) server.execute(() -> BladeEquipmentService.reload(server));
            onClose();
        } catch (RuntimeException | IOException ex) {
            error = label("error").getString() + " " + ex.getMessage();
        }
    }

    @Override
    public void onClose() {
        minecraft.setScreen(parent);
    }

    @Override
    public void render(GuiGraphics g, int x, int y, float partial) {
        renderBackground(g);
        super.render(g, x, y, partial);
        g.drawCenteredString(font, title, width / 2, 10, 0xffffff);
        if (page == 0) {
            g.drawString(font, label("radius"), left, 127, 0xffffff);
            g.drawString(font, label("chance"), left + span / 2, 127, 0xffffff);
            g.drawCenteredString(font, label("local"), width / 2, 154, 0xaaaaaa);
        } else {
            g.drawCenteredString(font, label(pages[page] + ".hint"), width / 2, 54, 0xcccccc);
        }
        if (!error.isEmpty()) g.drawCenteredString(font, font.plainSubstrByWidth(error, width - 12),
                width / 2, height - 39, 0xff8888);
    }
}

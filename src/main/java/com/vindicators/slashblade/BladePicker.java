package com.vindicators.slashblade;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.*;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import java.util.*;
import java.util.function.Consumer;

final class BladePicker extends Screen {
    private final Screen parent;
    private final Map<String,String> options;
    private final Set<String> taken;
    private final String current;
    private final Consumer<String> apply;
    private String query, selected;
    private int offset;
    private Button ok, prev, next;
    private final List<Button> rows = new ArrayList<>();
    private List<String> matches = List.of();

    BladePicker(Screen parent, Component title, Map<String,String> options, String current,
                Set<String> taken, Consumer<String> apply) {
        super(title);
        this.parent = parent;
        this.options = options;
        this.current = current;
        this.taken = taken;
        this.apply = apply;
        query = options == null && current != null ? current : "";
        selected = current;
    }

    private Component label(String key) { return Component.translatable("vsb.ui." + key); }

    @Override
    protected void init() {
        int span = Math.min(480, width - 32), left = (width - span) / 2;
        int top = options == null ? height / 2 - 18 : 30;
        EditBox input = addRenderableWidget(new EditBox(font, left + 1, top, span - 2, 19, title));
        input.setMaxLength(256);
        input.setHint(label(options == null ? "newPool" : "search"));
        input.setValue(query);
        input.setResponder(value -> {
            query = value;
            offset = 0;
            selected = null;
            refresh();
        });
        setInitialFocus(input);
        int bottom = height - 28;
        addRenderableWidget(Button.builder(Component.translatable("gui.cancel"), b -> onClose())
                .bounds(width / 2 - 118, bottom, 115, 20).build());
        ok = addRenderableWidget(Button.builder(label(current == null ? "create" : "choose"), b -> {
            apply.accept(selected);
            onClose();
        }).bounds(width / 2 + 3, bottom, 115, 20).build());
        rows.clear();
        if (options != null) {
            for (int y = 56; y + 20 <= bottom - 27; y += 22) {
                int index = rows.size();
                rows.add(addRenderableWidget(Button.builder(Component.empty(), b -> {
                    selected = matches.get(offset + index);
                    refresh();
                }).bounds(left, y, span, 20).build()));
            }
            prev = addRenderableWidget(Button.builder(Component.literal("<"), b -> move(-rows.size()))
                    .bounds(left, bottom - 24, 44, 20).build());
            next = addRenderableWidget(Button.builder(Component.literal(">"), b -> move(rows.size()))
                    .bounds(left + span - 44, bottom - 24, 44, 20).build());
        }
        refresh();
    }

    private void refresh() {
        if (options == null) {
            selected = query.trim();
            ok.active = !selected.isBlank() && (!taken.contains(selected) || selected.equals(current));
            return;
        }
        String needle = query.strip().toLowerCase(Locale.ROOT);
        matches = options.keySet().stream().filter(k -> !taken.contains(k) || k.equals(current))
                .filter(k -> display(k).toLowerCase(Locale.ROOT).contains(needle)).toList();
        ok.active = selected != null && matches.contains(selected);
        offset = Math.max(0, Math.min(offset, matches.size() - rows.size()));
        prev.active = offset > 0;
        next.active = offset + rows.size() < matches.size();
        for (int i = 0; i < rows.size(); i++) {
            Button button = rows.get(i);
            button.visible = offset + i < matches.size();
            if (!button.visible) continue;
            String id = matches.get(offset + i);
            String text = display(id);
            button.setMessage(Component.literal((id.equals(selected) ? "§a> " : "") + text));
            button.setTooltip(font.width(text) + 22 > button.getWidth() ? Tooltip.create(Component.literal(text)) : null);
        }
    }

    private String display(String id) {
        String name = options.get(id);
        return name.equals(id) ? id : name + "   ·   " + id;
    }

    private void move(int delta) {
        offset += delta;
        refresh();
    }

    @Override
    public boolean mouseScrolled(double x, double y, double delta) {
        if (options == null) return false;
        move(delta > 0 ? -1 : 1);
        return true;
    }

    @Override
    public void onClose() { minecraft.setScreen(parent); }

    @Override
    public void render(GuiGraphics g, int x, int y, float partial) {
        renderBackground(g);
        super.render(g, x, y, partial);
        g.drawCenteredString(font, title, width / 2, options == null ? height / 2 - 40 : 11, 0xffffff);
        if (options != null) {
            String info = matches.isEmpty() ? label("none").getString()
                    : (offset + 1) + "–" + Math.min(offset + rows.size(), matches.size()) + " / " + matches.size();
            g.drawCenteredString(font, info, width / 2, height - 46, 0xeeeeee);
        } else if (!ok.active && !query.isBlank()) {
            g.drawCenteredString(font, label("duplicate"), width / 2, height / 2 + 10, 0xff8888);
        }
    }
}
package com.vindicators.slashblade;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.components.Tooltip;
import net.minecraft.client.gui.screens.ConfirmScreen;
import com.google.gson.*;
import java.util.*;
import java.util.function.*;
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
    private final List<Runnable> headers = new ArrayList<>();
    private final Deque<View> history = new ArrayDeque<>();
    private final Set<EditBox> invalid = new HashSet<>();
    private record View(String name, Runnable layout, int offset) {}
    private View view;
    private int offset, limit, count;
    private GuiGraphics graphics;
    private BladeDraft draft;
    private BladeCatalog catalog;

    private String tr(String key) { return label(key).getString(); }

    private Button button(int x, int y, int w, String text, Runnable click) {
        Button b = addRenderableWidget(Button.builder(Component.literal(text), ignored -> {
            if (invalid.isEmpty()) click.run();
            else error = tr("invalid");
        }).bounds(x, y, w, 20).build());
        if (font.width(text) > w - 10) b.setTooltip(Tooltip.create(Component.literal(text)));
        return b;
    }

    private void header(int x, int w, String key) {
        headers.add(() -> graphics.drawCenteredString(font, label(key), x + w / 2, 54, 0xffdda0));
    }

    private void open(String name, Runnable layout) {
        history.push(new View(view.name(), view.layout(), offset));
        view = new View(name, layout, 0);
        offset = 0;
        rebuildWidgets();
    }

    private void back() {
        view = history.pop();
        offset = view.offset();
        rebuildWidgets();
    }

    private void field(int x, int y, int w, JsonObject obj, String key, int max, String title) {
        EditBox box = addRenderableWidget(new EditBox(font, x + 2, y + 1, w - 4, 18, label(title)));
        box.setMaxLength(64);
        box.setValue(obj.get(key).getAsString());
        box.setResponder(text -> {
            try {
                if (max > 1) {
                    int i = Integer.parseInt(text);
                    if (i < 1 || i > max) throw new NumberFormatException();
                    obj.addProperty(key, i);
                } else {
                    double d = Double.parseDouble(text);
                    if (!Double.isFinite(d) || d < 0 || (max == 1 && d > 1)) throw new NumberFormatException();
                    obj.addProperty(key, d);
                }
                invalid.remove(box);
                box.setTextColor(0xffffff);
                if (invalid.isEmpty()) error = "";
            } catch (NumberFormatException ex) {
                invalid.add(box);
                box.setTextColor(0xff6666);
                error = tr("invalid");
            }
        });
    }

    private void rows(int size, BiConsumer<Integer,Integer> row, Runnable add) {
        count = size;
        offset = Math.min(offset, Math.max(0, size - limit));
        int y = 68;
        for (int i = offset; i < Math.min(size, offset + limit); i++, y += 23) row.accept(i, y);
        button(width / 2 - 25, y, 50, "§a+", add).setTooltip(Tooltip.create(label("add")));
        if (size > limit) {
            button(left, y, 44, "<", () -> scroll(-limit)).active = offset > 0;
            button(left + span - 44, y, 44, ">", () -> scroll(limit)).active = offset + limit < size;
            int first = offset + 1, last = offset + limit, pos = y + 6;
            headers.add(() -> graphics.drawString(font, first + "–" + last + "/" + size, left + 49, pos, 0xdddddd));
        }
    }

    private boolean scroll(int delta) {
        if (count <= limit || !invalid.isEmpty()) return false;
        offset = Math.max(0, Math.min(count - limit, offset + delta));
        rebuildWidgets();
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double delta) {
        return scroll(delta > 0 ? -1 : 1);
    }

    private void remove(int y, String name, Runnable action) {
        button(left + span - 26, y, 26, "§c×", () ->
                minecraft.setScreen(new ConfirmScreen(yes -> {
                    if (yes) action.run();
                    minecraft.setScreen(this);
                }, label("confirm"), Component.literal(name)))).setTooltip(Tooltip.create(label("delete")));
    }

    private void poolsPage() {
        var names = new ArrayList<>(draft.pools.keySet());
        int half = (span - 30) / 2;
        header(left, half, "rename");
        header(left + half, half, "pools");
        rows(names.size(), (i,y) -> {
            String name = names.get(i);
            button(left, y, half - 3, name, () -> naming(name));
            button(left + half, y, half, tr("pools"), () -> open(name, () -> bladesPage(name)));
            remove(y, name + " · " + tr("unlink"), () -> draft.deletePool(name));
        }, () -> naming(null));
    }

    private void naming(String old) {
        minecraft.setScreen(new BladePicker(this, label(old == null ? "newPool" : "rename"), null,
                old, draft.pools.keySet(), value -> {
                    if (old == null) draft.addPool(value);
                    else draft.renamePool(old, value);
                }));
    }

    private void pick(String title, Map<String,String> options, String current, Set<String> taken,
                      Consumer<String> apply) {
        minecraft.setScreen(new BladePicker(this, label(title), options, current, taken, apply));
    }

    private void bladesPage(String name) {
        var blades = draft.pools.getAsJsonObject(name).getAsJsonArray("blades");
        int half = (span - 93) / 2;
        header(left, half, "blade");
        header(left + half, half, "enchants");
        header(left + span - 90, 58, "weight");
        rows(blades.size(), (i,y) -> {
            var blade = blades.get(i).getAsJsonObject();
            String id = blade.get("id").getAsString();
            String display = catalog.blades.getOrDefault(id, id);
            button(left, y, half - 3, display, () -> pick("blade", catalog.blades, id, Set.of(),
                    value -> blade.addProperty("id", value))).setTooltip(Tooltip.create(Component.literal(display + "\n" + id)));
            var ench = blade.has("enchantments") && !blade.get("enchantments").isJsonNull()
                    ? blade.getAsJsonObject("enchantments") : new JsonObject();
            var summary = new StringJoiner(", ");
            ench.entrySet().forEach(e -> summary.add(catalog.enchants.getOrDefault(e.getKey(), e.getKey())
                    + " " + e.getValue().getAsInt()));
            button(left + half, y, half, ench.size() == 0 ? tr("enchants") + " +" : summary.toString(), () -> {
                if (ench.size() == 0) pick("enchants", catalog.enchants, null, Set.of(), key -> {
                    ench.addProperty(key, 1);
                    blade.add("enchantments", ench);
                    open(display, () -> weights(ench, true));
                });
                else open(display, () -> weights(ench, true));
            });
            field(left + span - 90, y, 58, blade, "weight", 0, "weight");
            remove(y, display + " · " + id, () -> blades.remove(i));
        }, () -> pick("blade", catalog.blades, null, Set.of(), id -> {
            JsonObject blade = new JsonObject();
            blade.addProperty("id", id);
            blade.addProperty("weight", 1);
            blades.add(blade);
            offset = Math.max(0, blades.size() - limit);
        }));
    }

    private void weights(JsonObject entries, boolean enchant) {
        var keys = new ArrayList<>(entries.keySet());
        Map<String,String> options = new LinkedHashMap<>();
        if (enchant) options.putAll(catalog.enchants);
        else draft.pools.keySet().forEach(name -> options.put(name, name));
        String title = enchant ? "enchants" : "pools";
        String number = enchant ? "level" : "weight";
        header(left, span - 115, title);
        header(left + span - 112, 80, number);
        rows(keys.size(), (i,y) -> {
            String key = keys.get(i);
            String name = options.getOrDefault(key, key);
            button(left, y, span - 116, name, () -> pick(title, options, key, entries.keySet(),
                    value -> BladeDraft.rename(entries, key, value)));
            field(left + span - 112, y, 80, entries, key, enchant ? 255 : 0, number);
            remove(y, name, () -> entries.remove(key));
        }, () -> pick(title, options, null, entries.keySet(), value -> {
            entries.addProperty(value, 1);
            offset = Math.max(0, entries.size() - limit);
        }));
    }

    private void mobsPage() {
        int right = left + span;
        header(left, span - 212, "mob");
        header(right - 210, 51, "equip");
        header(right - 156, 70, "prob");
        header(right - 84, 52, "ai");
        rows(draft.mobs.size(), (i,y) -> {
            var mob = draft.mobs.get(i);
            String id = mob.id();
            String name = catalog.mobs.getOrDefault(id, id);
            button(left, y, span - 213, name, () -> open(name, () -> weights(mob.equipment(), false)))
                    .setTooltip(Tooltip.create(Component.literal(name + "\n" + id)));
            button(right - 210, y, 51, tr("equip"), () -> open(name, () -> weights(mob.equipment(), false)));
            field(right - 156, y, 70, mob.settings(), "arm_chance", 1, "prob");
            field(right - 84, y, 52, mob.settings(), "AI_level", 6, "ai");
            remove(y, name + " · " + id, () -> draft.mobs.remove((int)i));
        }, () -> {
            var taken = new HashSet<String>();
            draft.mobs.forEach(m -> taken.add(m.id().contains(":") ? m.id() : "minecraft:" + m.id()));
            pick("mob", catalog.mobs, null, taken, id -> {
                draft.addMob(id);
                offset = Math.max(0, draft.mobs.size() - limit);
            });
        });
    }

    private int page, left, span;
    private String error = "";
    private boolean readable;

    public BladeConfigScreen(Screen parent) {
        super(Component.literal("Vindicator's Slash Blade"));
        this.parent = parent;
        try {
            drafts[1] = Files.readString(pools);
            drafts[2] = Files.readString(groups);
            draft = new BladeDraft(drafts[1], drafts[2]);
            readable = true;
        } catch (RuntimeException | IOException ex) {
            error = String.valueOf(ex.getMessage());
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
        headers.clear();
        invalid.clear();
        count = 0;
        limit = Math.max(1, (height - 137) / 23);
        if (readable) error = "";
        span = Math.min(width - 24, 520);
        left = (width - span) / 2;
        if (!history.isEmpty()) {
            button(left, 29, 75, tr("back"), this::back);
            headers.add(() -> graphics.drawCenteredString(font, font.plainSubstrByWidth(view.name(), span - 156),
                    width / 2, 35, 0xffdda0));
        } else for (int i = 0; i < pages.length; i++) {
            int index = i;
            addRenderableWidget(Button.builder(label(pages[i]), button -> {
                if (!invalid.isEmpty()) return;
                page = index;
                offset = 0;
                view = new View("", index == 1 ? this::poolsPage : this::mobsPage, 0);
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
        } else if (readable) {
            if (catalog == null) catalog = new BladeCatalog();
            view.layout().run();
        }
        addRenderableWidget(Button.builder(history.isEmpty() ? Component.translatable("gui.cancel") : label("back"), b -> onClose())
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
            if (!invalid.isEmpty()) throw new IllegalArgumentException(tr("invalid"));
            drafts[1] = draft.blades();
            drafts[2] = draft.rules();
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
            minecraft.setScreen(parent);
        } catch (RuntimeException | IOException ex) {
            error = label("error").getString() + " " + ex.getMessage();
        }
    }

    @Override
    public void onClose() {
        if (!history.isEmpty()) { back(); return; }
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
            graphics = g;
            headers.forEach(Runnable::run);
            graphics = null;
        }
        if (!error.isEmpty()) g.drawCenteredString(font, font.plainSubstrByWidth(error, width - 12),
                width / 2, height - 39, 0xff8888);
    }
}

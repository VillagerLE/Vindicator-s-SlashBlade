package com.vindicators.slashblade;

import com.electronwill.nightconfig.toml.TomlParser;
import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** Import pre-1.2 lists before the loader removes obsolete TOML keys. */
final class BladeMigration {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().create();

    private BladeMigration() {}

    static int defaultLevel(String id) {
        return switch (id) {
            case "minecraft:vindicator", "vindicator" -> 6;
            case "guardvillagers:guard" -> 4;
            default -> 1;
        };
    }

    static void upgrade(Path directory, Path toml) throws IOException {
        Path file = directory.resolve("born_with_blade.json");
        boolean existing = Files.isRegularFile(file);
        var legacy = new LinkedHashMap<String, Integer>();
        List<String> born = List.of("minecraft:vindicator");
        double chance = 1;
        if (Files.isRegularFile(toml)) {
            var config = new TomlParser().parse(Files.readString(toml));
            if (config.contains("bladerWhitelist") || config.contains("bornWithBladeWhitelist")
                    || config.contains("bornWithBladeChance")) {
                backup(toml);
                List<String> entries = config.getOrElse("bladerWhitelist", List.of());
                for (String entry : entries) {
                    String[] parts = entry.split(",", -1);
                    String id = parts[0].trim();
                    if (!id.isEmpty()) legacy.put(id, parts.length > 1 && parts[1].trim().matches("[1-6]")
                            ? Integer.parseInt(parts[1].trim()) : 1);
                }
                born = config.getOrElse("bornWithBladeWhitelist", born);
                Number oldChance = config.getOrElse("bornWithBladeChance", 1.0);
                chance = oldChance.doubleValue();
            }
        }
        boolean custom = !born.equals(List.of("minecraft:vindicator")) || chance != 1;
        if (!existing && custom) {
            JsonObject group = new JsonObject();
            group.add("mobs", JSON.toJsonTree(born));
            group.addProperty("arm_chance", chance);
            group.add("pools", JSON.toJsonTree(Map.of("all", 1)));
            JsonObject groups = new JsonObject();
            groups.add("default", group);
            JsonObject root = new JsonObject();
            root.add("groups", groups);
            Files.writeString(file, JSON.toJson(root), java.nio.file.StandardOpenOption.CREATE_NEW);
        }
        BladePools.ensureFiles(directory);
        JsonObject root = JsonParser.parseString(Files.readString(file)).getAsJsonObject();
        JsonObject groups = root.getAsJsonObject("groups");
        if (groups == null) throw new IOException("Missing groups in " + file);
        if (existing && groups.entrySet().stream().allMatch(e -> e.getValue().getAsJsonObject().has("AI_level"))) return;

        JsonObject updated = new JsonObject();
        for (var entry : groups.entrySet()) {
            String name = entry.getKey();
            JsonObject group = entry.getValue().getAsJsonObject();
            Map<Integer, JsonArray> levels = new LinkedHashMap<>();
            for (var mob : group.getAsJsonArray("mobs")) {
                String id = mob.getAsString().trim();
                int level = legacy.getOrDefault(id, defaultLevel(id));
                legacy.remove(id);
                levels.computeIfAbsent(level, key -> new JsonArray()).add(mob);
            }
            if (existing && group.has("AI_level")) {
                updated.add(name, group);
                continue;
            }
            if (levels.isEmpty()) levels.put(1, new JsonArray());
            for (var part : levels.entrySet()) {
                String key = name;
                if (updated.has(key)) {
                    key += "_lvl" + part.getKey();
                    while (groups.has(key) || updated.has(key)) key += "_";
                }
                JsonObject split = new JsonObject();
                split.add("mobs", part.getValue());
                split.addProperty("AI_level", part.getKey());
                group.entrySet().forEach(field -> {
                    if (!split.has(field.getKey())) split.add(field.getKey(), field.getValue());
                });
                updated.add(key, split);
            }
        }
        // A former AI-only entry must never start receiving free blades.
        int index = 0;
        for (var entry : legacy.entrySet()) {
            String name;
            do { name = "legacy_" + ++index; } while (updated.has(name));
            JsonObject extra = new JsonObject();
            extra.add("mobs", JSON.toJsonTree(List.of(entry.getKey())));
            extra.addProperty("AI_level", entry.getValue());
            extra.addProperty("arm_chance", 0);
            extra.add("pools", new JsonObject());
            updated.add(name, extra);
        }
        if (updated.equals(groups)) return;
        root.add("groups", updated);
        if (existing) backup(file);
        Path temp = Files.createTempFile(directory, "vsb-", ".tmp");
        try {
            Files.writeString(temp, JSON.toJson(root));
            Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(temp);
        }
    }

    private static void backup(Path file) throws IOException {
        Path backup = file.resolveSibling(file.getFileName() + ".pre-1.2.bak");
        if (Files.notExists(backup)) Files.copy(file, backup);
    }
}

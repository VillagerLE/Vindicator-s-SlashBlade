package com.vindicators.slashblade;

import com.google.gson.*;
import java.util.*;

final class BladeDraft {
    private static final Gson JSON = new GsonBuilder().setPrettyPrinting().disableHtmlEscaping().create();
    private final JsonObject poolFile, mobFile;
    final JsonObject pools;
    final List<MobRow> mobs = new ArrayList<>();

    record MobRow(String group, String id, JsonObject settings) {
        JsonObject equipment() { return settings.getAsJsonObject("pools"); }
    }

    BladeDraft(String blades, String rules) {
        BladePools.validate(blades, rules);
        poolFile = JsonParser.parseString(blades).getAsJsonObject();
        mobFile = JsonParser.parseString(rules).getAsJsonObject();
        pools = poolFile.getAsJsonObject("pools");
        mobFile.getAsJsonObject("groups").entrySet().forEach(entry -> {
            JsonObject settings = entry.getValue().getAsJsonObject().deepCopy();
            for (JsonElement mob : settings.remove("mobs").getAsJsonArray())
                mobs.add(new MobRow(entry.getKey(), mob.getAsString(), settings.deepCopy()));
        });
    }

    void addMob(String id) {
        var settings = new JsonObject();
        settings.addProperty("AI_level", 1);
        settings.addProperty("arm_chance", 1.0);
        settings.add("pools", new JsonObject());
        mobs.add(new MobRow(id, id, settings));
    }

    void addPool(String name) {
        if (name.isBlank() || pools.has(name)) throw new IllegalArgumentException(name);
        var pool = new JsonObject();
        pool.add("blades", new JsonArray());
        pools.add(name, pool);
    }

    static void rename(JsonObject map, String old, String name) {
        if (old.equals(name) || !map.has(old)) return;
        if (name.isBlank() || map.has(name)) throw new IllegalArgumentException(name);
        var copy = new LinkedHashMap<String, JsonElement>();
        map.entrySet().forEach(e -> copy.put(old.equals(e.getKey()) ? name : e.getKey(), e.getValue()));
        map.entrySet().clear();
        copy.forEach(map::add);
    }

    void renamePool(String old, String name) {
        rename(pools, old, name);
        mobs.forEach(m -> rename(m.equipment(), old, name));
    }

    void deletePool(String name) {
        pools.remove(name);
        mobs.forEach(m -> m.equipment().remove(name));
    }

    String blades() { return JSON.toJson(poolFile); }

    String rules() {
        var groups = new JsonObject();
        var original = mobFile.getAsJsonObject("groups");
        original.entrySet().forEach(e -> {
            if (e.getValue().getAsJsonObject().getAsJsonArray("mobs").isEmpty())
                groups.add(e.getKey(), e.getValue());
        });
        var variants = new HashMap<String, Map<JsonObject, JsonArray>>();
        for (var mob : mobs) {
            var bySettings = variants.computeIfAbsent(mob.group, key -> new HashMap<>());
            bySettings.computeIfAbsent(mob.settings, settings -> {
                String key = mob.group;
                for (int i = 2; groups.has(key); i++) {
                    key = mob.group + "_" + i;
                    while (original.has(key)) key = mob.group + "_" + (++i);
                }
                var group = new JsonObject();
                var ids = new JsonArray();
                group.add("mobs", ids);
                settings.entrySet().forEach(e -> group.add(e.getKey(), e.getValue()));
                groups.add(key, group);
                return ids;
            }).add(mob.id);
        }
        var result = mobFile.deepCopy();
        result.add("groups", groups);
        return JSON.toJson(result);
    }
}

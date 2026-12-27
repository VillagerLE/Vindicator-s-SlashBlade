package com.vindicators.slashblade;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonElement;
import com.google.gson.annotations.SerializedName;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.io.Reader;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.DoubleSupplier;

import static com.vindicators.slashblade.VindicatorsSlashBlade.LOGGER;

/** Resolve both files once per reload. Only registry keys are retained between spawns. */
final class BladePools {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    private record PoolFile(Map<String, Pool> pools) {}
    private record Pool(List<Blade> blades) {}
    private record Blade(String id, Double weight, Map<String, JsonElement> enchantments) {}
    record Choice(ResourceLocation id, Map<ResourceLocation, Integer> enchantments) {}
    private record MobFile(Map<String, Group> groups) {}
    private record Group(List<String> mobs, @SerializedName("AI_level") JsonElement aiLevel,
                         @SerializedName("arm_chance") Double chance,
                         Map<String, Double> pools) {}

    private BladePools() {}

    static Map<ResourceLocation, Rule> load(Path directory, Set<ResourceLocation> available,
                                            Set<ResourceLocation> enchantmentIds) throws IOException {
        ensureFiles(directory);
        return compile(read(directory.resolve("blade_pool.json"), PoolFile.class),
                read(directory.resolve("born_with_blade.json"), MobFile.class), available, enchantmentIds);
    }

    private static void copyDefault(Path file) throws IOException {
        try (var input = BladePools.class.getResourceAsStream("/" + file.getFileName())) {
            if (input == null) throw new IOException("Missing bundled " + file.getFileName());
            Files.copy(input, file);
        }
    }

    static void ensureFiles(Path directory) throws IOException {
        Files.createDirectories(directory);
        Path pools = directory.resolve("blade_pool.json");
        Path groups = directory.resolve("born_with_blade.json");
        if (Files.notExists(pools)) copyDefault(pools);
        if (Files.notExists(groups)) copyDefault(groups);
    }

    static void validate(String poolText, String mobText) {
        var pools = required(GSON.fromJson(poolText, PoolFile.class), "blade_pool.json");
        var mobs = required(GSON.fromJson(mobText, MobFile.class), "born_with_blade.json");
        var ids = new java.util.HashSet<ResourceLocation>();
        var enchants = new java.util.HashSet<ResourceLocation>();
        for (Pool pool : required(pools.pools, "pools").values()) {
            for (Blade blade : required(required(pool, "pool").blades, "blades")) {
                String id = required(required(blade, "blade").id, "id");
                if (!id.equals("*")) ids.add(required(ResourceLocation.tryParse(id), "blade ID " + id));
                if (blade.enchantments != null) blade.enchantments.forEach((key, level) -> {
                    enchants.add(required(ResourceLocation.tryParse(key), "enchantment " + key));
                    if (level == null || !level.isJsonPrimitive() || !level.getAsJsonPrimitive().isNumber()
                            || level.getAsDouble() != level.getAsInt() || level.getAsInt() < 1 || level.getAsInt() > 255)
                        throw new IllegalArgumentException(key + " (1-255)");
                });
            }
        }
        for (Group group : required(mobs.groups, "groups").values()) {
            for (String mob : required(required(group, "group").mobs, "mobs")) {
                if (ResourceLocation.tryParse(mob) == null) throw new IllegalArgumentException("Invalid mob " + mob);
            }
            for (String name : required(required(group, "group").pools, "pools").keySet()) {
                if (!pools.pools.containsKey(name)) throw new IllegalArgumentException("Unknown pool " + name);
            }
        }
        compile(pools, mobs, ids, enchants);
    }

    private static <T> T read(Path file, Class<T> type) throws IOException {
        try (Reader reader = Files.newBufferedReader(file)) {
            return required(GSON.fromJson(reader, type), file.toString());
        } catch (RuntimeException e) {
            throw new IOException("Invalid JSON in " + file, e);
        }
    }

    private static Map<ResourceLocation, Rule> compile(PoolFile poolFile, MobFile mobFile,
                                                      Set<ResourceLocation> available, Set<ResourceLocation> enchantmentIds) {
        Map<String, Table<Choice>> pools = new HashMap<>();
        required(poolFile.pools, "blade_pool.json: pools").forEach((name, pool) -> {
            String path = "blade_pool.json: " + name;
            Table<Choice> table = new Table<>();
            for (Blade blade : required(required(pool, path).blades, path + ".blades")) {
                String key = required(required(blade, path).id, path + ".id");
                double weight = weight(blade.weight, path + " / " + key);
                var enchantments = parseEnchantments(blade.enchantments, enchantmentIds, path + " / " + key);
                if ("*".equals(key)) {
                    available.forEach(id -> table.add(new Choice(id, enchantments), weight));
                } else {
                    ResourceLocation id = ResourceLocation.tryParse(key);
                    if (id == null || !available.contains(id)) {
                        LOGGER.warn("{}: unknown blade '{}', skipping", path, key);
                        continue;
                    }
                    table.add(new Choice(id, enchantments), weight);
                }
            }
            if (!table.entries.isEmpty()) {
                pools.put(name, table);
            } else {
                LOGGER.warn("{} has no selectable blades", path);
            }
        });

        Map<ResourceLocation, Rule> rules = new HashMap<>();
        required(mobFile.groups, "born_with_blade.json: groups").forEach((name, group) -> {
            String path = "born_with_blade.json: " + name;
            double chance = required(required(group, path).chance, path + ".arm_chance");
            JsonElement level = required(group.aiLevel, path + ".AI_level");
            if (!level.isJsonPrimitive() || !level.getAsJsonPrimitive().isNumber()
                    || !level.getAsString().matches("[1-6]")) {
                throw new IllegalArgumentException(path + ": AI_level must be an integer from 1 to 6");
            }
            int aiLevel = level.getAsInt();
            if (!(chance >= 0 && chance <= 1)) {
                throw new IllegalArgumentException(path + ": arm_chance must be between 0 and 1");
            }
            Table<Table<Choice>> choices = new Table<>();
            required(group.pools, path + ".pools").forEach((key, value) -> {
                double weight = weight(value, path + " / " + key);
                if (!pools.containsKey(key)) {
                    LOGGER.warn("{}: missing or empty pool '{}', skipping", path, key);
                } else {
                    choices.add(pools.get(key), weight);
                }
            });
            Rule rule = new Rule(chance, choices, aiLevel);
            for (String mob : required(group.mobs, path + ".mobs")) {
                ResourceLocation id = ResourceLocation.tryParse(required(mob, path + ".mobs[]").trim());
                if (id == null || id.getPath().isBlank()) {
                    throw new IllegalArgumentException(path + ": invalid mob id " + mob);
                }
                if (rules.putIfAbsent(id, rule) != null) {
                    throw new IllegalArgumentException(path + ": duplicate mob " + mob);
                }
            }
        });
        return Map.copyOf(rules);
    }

    private static Map<ResourceLocation, Integer> parseEnchantments(Map<String, JsonElement> values,
                                                                   Set<ResourceLocation> registered, String path) {
        if (values == null || values.isEmpty()) return Map.of();
        Map<ResourceLocation, Integer> result = new HashMap<>();
        values.forEach((key, value) -> {
            ResourceLocation id = ResourceLocation.tryParse(key);
            if (id == null || !registered.contains(id)) {
                LOGGER.warn("{}: unknown enchantment '{}', skipping", path, key);
                return;
            }
            if (value != null && value.isJsonPrimitive() && value.getAsJsonPrimitive().isNumber()) {
                double level = value.getAsDouble();
                if (level >= 1 && level <= 255 && level == (int) level) {
                    result.put(id, (int) level);
                    return;
                }
            }
            LOGGER.warn("{}: invalid level for '{}', expected integer 1-255, skipping", path, key);
        });
        return Map.copyOf(result);
    }

    private static <T> T required(T value, String path) {
        if (value == null) {
            throw new IllegalArgumentException("Missing " + path);
        }
        return value;
    }

    private static double weight(Double value, String path) {
        if (value == null || !Double.isFinite(value) || value < 0) {
            throw new IllegalArgumentException(path + ": expected a non-negative weight");
        }
        return value;
    }

    record Rule(double chance, Table<Table<Choice>> pools, int aiLevel) {
        Table<Choice> rollPool(DoubleSupplier random) {
            if (chance == 0 || (chance < 1 && random.getAsDouble() >= chance)) {
                return null;
            }
            return pools.pick(random);
        }
    }

    static final class Table<T> {
        private record Entry<T>(T value, double upperBound) {}
        private final List<Entry<T>> entries = new ArrayList<>();
        private double total;

        private void add(T value, double weight) {
            if (weight == 0) return;
            total += weight;
            if (!Double.isFinite(total)) throw new IllegalArgumentException("Weight sum too large");
            entries.add(new Entry<>(value, total));
        }

        T pick(DoubleSupplier random) {
            if (entries.isEmpty()) return null;
            double roll = random.getAsDouble() * total;
            for (Entry<T> entry : entries) {
                if (roll < entry.upperBound) return entry.value;
            }
            return entries.get(entries.size() - 1).value;
        }
    }
}

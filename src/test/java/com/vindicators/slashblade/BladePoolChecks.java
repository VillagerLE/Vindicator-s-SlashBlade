package com.vindicators.slashblade;

import net.minecraft.nbt.ListTag;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import java.util.Map;
import net.minecraft.resources.ResourceLocation;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;

public final class BladePoolChecks {
    public static void main(String[] args) throws IOException {
        var mob = ResourceLocation.tryParse("minecraft:vindicator");
        var yamato = ResourceLocation.tryParse("slashblade:yamato");
        var other = ResourceLocation.tryParse("addon:blades/test");
        var sharpness = ResourceLocation.tryParse("minecraft:sharpness");
        var modded = ResourceLocation.tryParse("apotheosis:bane_of_illagers");
        var fire = ResourceLocation.tryParse("minecraft:fire_aspect");
        var registered = Set.of(sharpness, modded, fire);
        var ids = Set.of(yamato, other);
        Path dir = Files.createTempDirectory(Path.of("."), "blade-pools-");
        Path pools = dir.resolve("blade_pool.json");
        Path mobs = dir.resolve("born_with_blade.json");
        try {
            var iron = ResourceLocation.tryParse("slashblade:rodai_iron");
            var diamond = ResourceLocation.tryParse("slashblade:rodai_diamond");
            var fresh = BladePools.load(dir, Set.of(yamato, iron, diamond,
                    ResourceLocation.tryParse("slashblade:muramasa")), registered);
            BladePools.validate(Files.readString(pools), Files.readString(mobs));
                var draft = new BladeDraft(Files.readString(pools), Files.readString(mobs)
                        .replace("minecraft:vindicator" + (char)34, "minecraft:vindicator" + (char)34 + ", " + (char)34 + "minecraft:zombie" + (char)34));
                draft.renamePool("rin", "test");
                check(draft.mobs.get(0).equipment().has("test"), "rename references");
                draft.mobs.get(1).settings().addProperty("AI_level", 2);
                draft.addPool("new");
                draft.addMob("minecraft:husk");
                draft.deletePool("test");
                check(!draft.mobs.get(0).equipment().has("test"), "remove references");
                var savedDraft = new BladeDraft(draft.blades(), draft.rules());
                check(savedDraft.mobs.size() == 4 && savedDraft.mobs.get(0).settings().get("AI_level").getAsInt() == 6
                        && savedDraft.mobs.get(1).settings().get("AI_level").getAsInt() == 2, "split shared group");
            check(fresh.get(mob).rollPool(() -> 0).pick(() -> 0).id().equals(yamato), "rin");
            check(fresh.get(ResourceLocation.tryParse("guardvillagers:guard")).rollPool(() -> 0)
                    .pick(() -> 0.5).id().equals(iron), "ren");
            check(fresh.get(mob).aiLevel() == 6, "default vindicator");
            check(fresh.get(ResourceLocation.tryParse("guardvillagers:guard")).aiLevel() == 4, "default guard");
            var toml = dir.resolve("old.toml");
            Files.writeString(toml, """
                    bladerWhitelist = ["minecraft:vindicator, 5", "minecraft:pillager, 2", "minecraft:zombie, 3"]
                    """);
            Files.writeString(mobs, """
                    {"groups":{"mixed":{"mobs":["minecraft:vindicator","minecraft:pillager"],
                    "arm_chance":0.4,"pools":{"all":1}}}}
                    """);
            BladeMigration.upgrade(dir, toml);
            var migrated = BladePools.load(dir, ids, registered);
            check(migrated.get(mob).aiLevel() == 5, "old overrides default");
            check(migrated.get(ResourceLocation.tryParse("minecraft:pillager")).aiLevel() == 2, "split levels");
            check(migrated.get(ResourceLocation.tryParse("minecraft:zombie")).chance() == 0, "AI only");
            String saved = Files.readString(mobs);
            BladeMigration.upgrade(dir, toml);
            check(saved.equals(Files.readString(mobs)), "migration does not overwrite JSON");
            for (String invalid : List.of("0", "7", "1.5", "null")) {
                try {
                    BladePools.validate(Files.readString(pools), saved.replace("AI_level" + (char)34 + ": 5",
                            "AI_level" + (char)34 + ": " + invalid));
                    throw new AssertionError("Accepted AI_level " + invalid);
                } catch (IllegalArgumentException expected) {
                    check(expected.getMessage().contains("AI_level"), "level validation");
                }
            }
            var defaults = BladePools.load(dir, ids, registered).get(mob);
            check(defaults.rollPool(() -> 0.4) == null, "legacy chance");
            var all = defaults.rollPool(() -> 0.39);
            check(Set.of(all.pick(() -> 0).id(), all.pick(() -> 0.5).id()).equals(ids), "all includes add-ons");
            check(BladePools.load(dir, ids, registered).get(mob).chance() == 0.4, "no TOML overwrite");

            Files.writeString(pools, """
                    {"pools":{
                      "fixed":{"blades":[{"id":"slashblade:yamato","weight":1}]},
                      "empty":{"blades":[{"id":"missing:one","weight":1}]},
                      "mix":{"blades":[{"id":"missing:two","weight":99},
                                       {"id":"slashblade:yamato","weight":3},
                                       {"id":"addon:blades/test","weight":1}]}
                    }}
                    """);
            Files.writeString(mobs, """
                    {"groups":{
                      "raid":{"mobs":["minecraft:vindicator","minecraft:pillager"],"AI_level":3,"arm_chance":0.5,
                              "pools":{"empty":9,"missing":8,"fixed":1,"mix":3}},
                      "off":{"mobs":["minecraft:zombie"],"AI_level":3,"arm_chance":0,"pools":{"fixed":1}},
                      "empty":{"mobs":["minecraft:husk"],"AI_level":3,"arm_chance":1,"pools":{"empty":1}},
                      "one":{"mobs":["minecraft:witch"],"AI_level":3,"arm_chance":1,"pools":{"fixed":1,"mix":0}}
                    }}
                    """);
            var rules = BladePools.load(dir, ids, registered);
            var raid = rules.get(mob);
            check(rules.size() == 5 && raid == rules.get(ResourceLocation.tryParse("minecraft:pillager")), "whitelist");
            check(raid.rollPool(() -> 0.5) == null, "chance boundary");
            check(raid.rollPool(() -> 0.2499).pick(() -> 0.99).id().equals(yamato), "pool lower interval");
            var mix = raid.rollPool(() -> 0.25);
            check(mix.pick(() -> 0.7499).id().equals(yamato) && mix.pick(() -> 0.75).id().equals(other), "blade weights");
            check(rules.get(ResourceLocation.tryParse("minecraft:zombie")).rollPool(() -> 0) == null, "disabled");
            check(rules.get(ResourceLocation.tryParse("minecraft:husk")).rollPool(() -> 0) == null, "no fallback");
            check(rules.get(ResourceLocation.tryParse("minecraft:witch")).rollPool(() -> 0.99)
                    .pick(() -> 0.99).id().equals(yamato), "fixed blade");
            Files.writeString(mobs, "{broken");
            try {
                BladePools.load(dir, ids, registered);
                throw new AssertionError("Malformed JSON accepted");
            } catch (IOException expected) {
                check(Files.readString(mobs).equals("{broken"), "preserve invalid file");
            }
            Path examples = Path.of("..", "examples", "vindicators_slash_blade");
            Files.writeString(pools, Files.readString(examples.resolve("blade_pool.json")));
            Files.writeString(mobs, Files.readString(examples.resolve("born_with_blade.json")));
            var sange = ResourceLocation.tryParse("slashblade:sange");
            var muramasa = ResourceLocation.tryParse("slashblade:muramasa");
            var sample = BladePools.load(dir, Set.of(yamato, sange, muramasa), registered);
            check(sample.get(mob).rollPool(() -> 0.99).pick(() -> 0.99).id().equals(yamato), "sample fixed");
            var patrol = sample.get(ResourceLocation.tryParse("minecraft:pillager"));
            check(patrol.rollPool(() -> 0.5) == null, "sample chance");
            check(patrol.rollPool(() -> 0.1).pick(() -> 0.75).id().equals(sange), "sample common pool");
            check(sample.get(mob).rollPool(() -> 0).pick(() -> 0).enchantments()
                    .equals(Map.of(sharpness, 5, fire, 2)), "example enchantments");

            Files.writeString(pools, """
                    {"pools":{"yamato_only":{"blades":[
                      {"id":"slashblade:yamato","weight":1},
                      {"id":"slashblade:yamato","weight":1,"enchantments":{
                        "minecraft:sharpness":7,"apotheosis:bane_of_illagers":2,
                        "missing:test":1,"minecraft:fire_aspect":1.5}}]},
                      "common":{"blades":[{"id":"*","weight":1,"enchantments":{"minecraft:sharpness":256}}]}}}
                    """);
            var variant = BladePools.load(dir, ids, registered);
            var pool = variant.get(mob).rollPool(() -> 0);
            check(pool.pick(() -> 0).enchantments().isEmpty(), "unchanged variant");
            var levels = pool.pick(() -> 0.5).enchantments();
            check(levels.equals(Map.of(sharpness, 7, modded, 2)), "modded enchant and invalid entries");
            check(variant.get(ResourceLocation.tryParse("minecraft:pillager")).rollPool(() -> 0)
                    .pick(() -> 0).enchantments().isEmpty(), "out of range");
            var tags = new ListTag();
            tags.add(EnchantmentHelper.storeEnchantment(fire, 1));
            tags.add(EnchantmentHelper.storeEnchantment(sharpness, 2));
            tags.getCompound(1).putString("extra", "kept");
            BladeEnchantments.merge(tags, levels);
            check(tags.size() == 3 && tags.getCompound(1).getString("extra").equals("kept"), "merge");
            String json = BladeEnchantments.export(tags, registered);
            check(json.equals("""
                    "enchantments": {"apotheosis:bane_of_illagers":2,"minecraft:fire_aspect":1,"minecraft:sharpness":7}
                    """.trim()), "export");
            Files.writeString(pools, "{\"pools\":{\"yamato_only\":{\"blades\":[{\"id\":\"*\",\"weight\":1,"
                    + json + "}]}}}");
            var copied = BladePools.load(dir, ids, registered);
            check(copied.get(mob).rollPool(() -> 0).pick(() -> 0).enchantments()
                    .equals(Map.of(sharpness, 7, fire, 1, modded, 2)), "paste exported fragment into wildcard");
            System.out.println("Blade pool checks passed");
        } finally {
            Files.deleteIfExists(pools);
            Files.deleteIfExists(mobs);
            Files.deleteIfExists(dir.resolve("old.toml"));
            Files.deleteIfExists(dir.resolve("old.toml.pre-1.2.bak"));
            Files.deleteIfExists(dir.resolve("born_with_blade.json.pre-1.2.bak"));
            Files.delete(dir);
        }
    }

    private static void check(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}

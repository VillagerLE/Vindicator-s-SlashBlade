package com.vindicators.slashblade;

import com.google.gson.Gson;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import java.util.HashMap;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;

final class BladeEnchantments {
    private static final Gson GSON = new Gson();

    private BladeEnchantments() {}

    // Update in place so custom fields and unrelated native enchantments survive.
    static void merge(ListTag tags, Map<ResourceLocation, Integer> configured) {
        var remaining = new HashMap<>(configured);
        for (int i = 0; i < tags.size(); i++) {
            var tag = tags.getCompound(i);
            var id = EnchantmentHelper.getEnchantmentId(tag);
            if (id == null) continue;
            Integer level = configured.get(id);
            if (level != null) {
                EnchantmentHelper.setEnchantmentLevel(tag, level);
                remaining.remove(id);
            }
        }
        remaining.forEach((id, level) -> tags.add(EnchantmentHelper.storeEnchantment(id, level)));
    }

    static String export(ListTag tags, Set<ResourceLocation> registered) {
        Map<String, Integer> levels = new TreeMap<>();
        for (int i = 0; i < tags.size(); i++) {
            var tag = tags.getCompound(i);
            var id = EnchantmentHelper.getEnchantmentId(tag);
            int level = EnchantmentHelper.getEnchantmentLevel(tag);
            if (id != null && registered.contains(id) && level > 0) levels.put(id.toString(), level);
        }
        return levels.isEmpty() ? "" : "\"enchantments\": " + GSON.toJson(levels);
    }
}

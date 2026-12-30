package com.vindicators.slashblade;

import com.google.gson.Gson;
import net.minecraft.core.RegistryAccess;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;

import java.util.Map;
import java.util.TreeMap;

final class BladeEnchantments {
    private static final Gson GSON = new Gson();

    private BladeEnchantments() {}

    static void merge(ItemStack blade, Map<ResourceLocation, Integer> levels, RegistryAccess access) {
        var registry = access.registryOrThrow(Registries.ENCHANTMENT);
        EnchantmentHelper.updateEnchantments(blade, mutable -> levels.forEach((id, level) ->
                registry.getHolder(id).ifPresent(holder -> mutable.set(holder, level))));
    }

    static String export(ItemStack stack) {
        Map<ResourceLocation, Integer> levels = new TreeMap<>();
        for (var entry : EnchantmentHelper.getEnchantmentsForCrafting(stack).entrySet()) {
            entry.getKey().unwrapKey().ifPresent(key -> levels.put(key.location(), entry.getIntValue()));
        }
        return format(levels);
    }

    static String format(Map<ResourceLocation, Integer> levels) {
        Map<String, Integer> sorted = new TreeMap<>();
        levels.forEach((id, level) -> sorted.put(id.toString(), level));
        return sorted.isEmpty() ? "" : "\"enchantments\": " + GSON.toJson(sorted);
    }
}

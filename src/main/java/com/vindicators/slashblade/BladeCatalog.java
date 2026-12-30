package com.vindicators.slashblade;

import com.google.gson.JsonParser;
import com.mojang.logging.LogUtils;
import mods.flammpfeil.slashblade.registry.slashblade.SlashBladeDefinition;
import net.minecraft.client.Minecraft;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.ai.attributes.DefaultAttributes;
import net.neoforged.fml.ModList;
import java.nio.file.*;
import java.io.IOException;
import java.util.*;

final class BladeCatalog {
    final Map<String,String> blades = new TreeMap<>(), mobs = new TreeMap<>(), enchants = new TreeMap<>();

    BladeCatalog() {
        blades.put("*", translate("vsb.ui.all"));
        for (var type : BuiltInRegistries.ENTITY_TYPE) {
            String id = BuiltInRegistries.ENTITY_TYPE.getKey(type).toString();
            if (DefaultAttributes.hasSupplier(type) && !id.equals("minecraft:player"))
                mobs.put(id, type.getDescription().getString());
        }
        var level = Minecraft.getInstance().level;
        if (level != null) {
            level.registryAccess().registry(SlashBladeDefinition.REGISTRY_KEY).ifPresent(registry ->
                registry.entrySet().forEach(e -> blades.put(e.getKey().location().toString(),
                        translate(e.getValue().getTranslationKey()))));
        }
        if (level != null) {
            level.registryAccess().registryOrThrow(net.minecraft.core.registries.Registries.ENCHANTMENT)
                    .entrySet().forEach(e -> enchants.put(e.getKey().location().toString(),
                            e.getValue().description().getString()));
        } else {
            var vanilla = net.minecraft.server.packs.repository.ServerPacksSource.createVanillaPackSource();
            vanilla.listResources(net.minecraft.server.packs.PackType.SERVER_DATA, "minecraft", "enchantment",
                    (id, stream) -> {
                        if (id.getPath().endsWith(".json")) {
                            String path = id.getPath().substring(12, id.getPath().length() - 5);
                            enchants.put("minecraft:" + path, translate("enchantment.minecraft." + path));
                        }
                    });
        }
        boolean scanBlades = blades.size() == 1;
        if (scanBlades || level == null) {
            for (var mod : ModList.get().getModFiles()) {
                Path data = mod.getFile().findResource("data");
                if (!Files.isDirectory(data)) continue;
                try (var namespaces = Files.list(data)) {
                    namespaces.forEach(ns -> {
                        if (scanBlades) scan(ns, "slashblade/named_blades", blades);
                        if (level == null) scan(ns, "enchantment", enchants);
                    });
                } catch (IOException | RuntimeException ex) {
                    LogUtils.getLogger().warn("Cannot list {}", data, ex);
                }
            }
        }
    }

    private static String translate(String key) { return Component.translatable(key).getString(); }

    private void scan(Path namespace, String folder, Map<String,String> out) {
        Path base = namespace.resolve(folder);
        if (!Files.isDirectory(base)) return;
        try (var paths = Files.walk(base)) {
            paths.filter(p -> p.toString().endsWith(".json")).forEach(p -> {
                String path = base.relativize(p).toString().replace('\\', '/');
                String id = namespace.getFileName() + ":" + path.substring(0, path.length() - 5);
                String key = "enchantment." + id.replace(':', '.');
                try (var reader = Files.newBufferedReader(p)) {
                    var json = JsonParser.parseReader(reader).getAsJsonObject();
                    if (out == blades) {
                        String name = json.has("name") ? json.get("name").getAsString() : id;
                        key = "item." + name.replace(':', '.');
                    } else if (json.has("description")) {
                        var desc = json.get("description");
                        if (desc.isJsonObject() && desc.getAsJsonObject().has("translate"))
                            key = desc.getAsJsonObject().get("translate").getAsString();
                        else if (desc.isJsonPrimitive()) {
                            out.put(id, desc.getAsString());
                            return;
                        }
                    }
                    out.put(id, translate(key));
                } catch (IOException | RuntimeException ex) {
                    LogUtils.getLogger().warn("Cannot read {}", p, ex);
                }
            });
        } catch (IOException | RuntimeException ex) {
            LogUtils.getLogger().warn("Cannot list {}", base, ex);
        }
    }
}
package com.vindicators.slashblade;

import mods.flammpfeil.slashblade.SlashBlade;
import mods.flammpfeil.slashblade.registry.slashblade.SlashBladeDefinition;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.event.OnDatapackSyncEvent;
import net.minecraftforge.event.server.ServerAboutToStartEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.io.IOException;
import java.util.Map;

@Mod.EventBusSubscriber(modid = VindicatorsSlashBlade.MODID)
public final class BladeEquipmentService {
    private static volatile Map<ResourceLocation, BladePools.Rule> rules = Map.of();

    private BladeEquipmentService() {
    }

    @SubscribeEvent
    public static void onStart(ServerAboutToStartEvent event) {
        reload(event.getServer());
    }

    @SubscribeEvent
    public static void onSync(OnDatapackSyncEvent event) {
        if (event.getPlayer() == null) {
            reload(event.getPlayerList().getServer());
        }
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent event) {
        rules = Map.of();
    }

    static void reload(MinecraftServer server) {
        try {
            Registry<SlashBladeDefinition> registry = server.registryAccess()
                    .registryOrThrow(SlashBladeDefinition.REGISTRY_KEY);
            var previous = rules;
            rules = BladePools.load(VindicatorsSlashBlade.directory(), registry.keySet(),
                    ForgeRegistries.ENCHANTMENTS.getKeys());
            if (server.overworld() != null) {
                for (var level : server.getAllLevels()) {
                    for (var entity : level.getAllEntities()) {
                        if (!(entity instanceof net.minecraft.world.entity.PathfinderMob mob)) continue;
                        var before = previous.get(BuiltInRegistries.ENTITY_TYPE.getKey(mob.getType()));
                        var after = ruleFor(mob.getType());
                        if ((before == null ? 0 : before.aiLevel()) != (after == null ? 0 : after.aiLevel())) {
                            BladerEventHandler.refreshGoals(mob, after);
                        }
                    }
                }
            }
            VindicatorsSlashBlade.LOGGER.info("Loaded blade equipment rules for {} entity types", rules.size());
        } catch (IOException | RuntimeException e) {
            VindicatorsSlashBlade.LOGGER.error("Cannot load blade pools. Keeping {} previous rules", rules.size(), e);
        }
    }

    static BladePools.Rule ruleFor(EntityType<?> type) {
        return rules.get(BuiltInRegistries.ENTITY_TYPE.getKey(type));
    }

    static void equip(Mob mob, BladePools.Rule rule) {
        BladePools.Table<BladePools.Choice> pool = rule.rollPool(mob.getRandom()::nextDouble);
        if (pool == null) return;
        Registry<SlashBladeDefinition> registry = SlashBlade.getSlashBladeDefinitionRegistry(mob.level());
        // Add-ons may cancel getBlade(). Retry only within the chosen pool.
        for (int attempt = 0; attempt < 20; attempt++) {
            BladePools.Choice choice = pool.pick(mob.getRandom()::nextDouble);
            SlashBladeDefinition definition = registry.get(choice.id());
            if (definition == null) continue;
            ItemStack blade = definition.getBlade();
            if (blade != null && !blade.isEmpty()) {
                if (!choice.enchantments().isEmpty()) {
                    var tags = blade.getEnchantmentTags();
                    BladeEnchantments.merge(tags, choice.enchantments());
                    blade.getOrCreateTag().put(ItemStack.TAG_ENCH, tags);
                }
                mob.setDropChance(EquipmentSlot.MAINHAND, Config.BLADE_DROP_CHANCE.get().floatValue());
                mob.setItemInHand(InteractionHand.MAIN_HAND, blade);
                return;
            }
        }
    }
}

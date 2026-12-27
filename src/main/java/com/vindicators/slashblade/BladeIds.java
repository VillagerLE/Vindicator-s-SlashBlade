package com.vindicators.slashblade;

import com.mojang.brigadier.arguments.IntegerArgumentType;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import mods.flammpfeil.slashblade.registry.slashblade.SlashBladeDefinition;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.core.Registry;
import net.minecraft.network.chat.ClickEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.HoverEvent;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.EnchantedBookItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.ItemTooltipEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.List;

import static net.minecraft.commands.Commands.argument;
import static net.minecraft.commands.Commands.literal;

@Mod.EventBusSubscriber(modid = VindicatorsSlashBlade.MODID)
public final class BladeIds {
    private static final int PAGE_SIZE = 8;

    private BladeIds() {}

    // The translation key identifies candidates. Only registry keys can be used in blade_pool.json.
    private static List<ResourceLocation> matches(Level level, ItemStack stack) {
        String key = stack.getCapability(ItemSlashBlade.BLADESTATE)
                .map(state -> state.getTranslationKey()).orElse("");
        if (key.isBlank()) return List.of();
        return level.registryAccess().registry(SlashBladeDefinition.REGISTRY_KEY)
                .map(registry -> registry.entrySet().stream()
                        .filter(entry -> key.equals(entry.getValue().getTranslationKey()))
                        .map(entry -> entry.getKey().location()).sorted().toList())
                .orElse(List.of());
    }

    @SubscribeEvent
    public static void onTooltip(ItemTooltipEvent event) {
        if (!event.getFlags().isAdvanced() || event.getEntity() == null) return;
        for (ResourceLocation id : matches(event.getEntity().level(), event.getItemStack())) {
            event.getToolTip().add(Component.translatable("vsb.blade_id", id.toString())
                    .withStyle(ChatFormatting.DARK_AQUA));
        }
    }

    @SubscribeEvent
    public static void onCommands(RegisterCommandsEvent event) {
        event.getDispatcher().register(literal("vsb")
                .then(literal("enchants").executes(context -> {
                    var player = context.getSource().getPlayerOrException();
                    var stack = player.getMainHandItem();
                    var tags = stack.getItem() instanceof EnchantedBookItem
                            ? EnchantedBookItem.getEnchantments(stack) : stack.getEnchantmentTags();
                    String json = BladeEnchantments.export(tags, ForgeRegistries.ENCHANTMENTS.getKeys());
                    if (json.isEmpty()) {
                        context.getSource().sendFailure(Component.translatable("vsb.no_enchantments"));
                        return 0;
                    }
                    player.sendSystemMessage(copyable(json, "vsb.copy_enchantments"));
                    return 1;
                }))
                .then(literal("bladeid").executes(context -> {
                    var player = context.getSource().getPlayerOrException();
                    var ids = matches(player.level(), player.getMainHandItem());
                    if (ids.isEmpty()) {
                        context.getSource().sendFailure(Component.translatable("vsb.no_match"));
                    }
                    for (ResourceLocation id : ids) {
                        player.sendSystemMessage(Component.translatable("vsb.blade_id", copyable(id)));
                    }
                    return ids.size();
                }))
                .then(literal("blades")
                        .executes(context -> list(context.getSource(), 1))
                        .then(argument("page", IntegerArgumentType.integer(1))
                                .executes(context -> list(context.getSource(),
                                        IntegerArgumentType.getInteger(context, "page"))))));
    }

    private static Component copyable(ResourceLocation id) {
        return copyable(id.toString(), "vsb.copy");
    }

    private static Component copyable(String text, String hint) {
        return Component.literal(text).withStyle(style -> style.withColor(ChatFormatting.AQUA)
                .withClickEvent(new ClickEvent(ClickEvent.Action.COPY_TO_CLIPBOARD, text))
                .withHoverEvent(new HoverEvent(HoverEvent.Action.SHOW_TEXT, Component.translatable(hint))));
    }

    private static int list(CommandSourceStack source, int page) {
        Registry<SlashBladeDefinition> registry = source.getLevel().registryAccess()
                .registryOrThrow(SlashBladeDefinition.REGISTRY_KEY);
        var ids = registry.keySet().stream().sorted().toList();
        int pages = Math.max(1, (ids.size() + PAGE_SIZE - 1) / PAGE_SIZE);
        if (page > pages) {
            source.sendFailure(Component.translatable("vsb.invalid_page", pages));
            return 0;
        }
        Component header = Component.translatable("vsb.blades", page, pages);
        source.sendSuccess(() -> header, false);
        int start = (page - 1) * PAGE_SIZE;
        for (ResourceLocation id : ids.subList(start, Math.min(start + PAGE_SIZE, ids.size()))) {
            source.sendSuccess(() -> Component.translatable(registry.get(id).getTranslationKey())
                    .append("  ").append(copyable(id)), false);
        }
        return ids.size();
    }
}

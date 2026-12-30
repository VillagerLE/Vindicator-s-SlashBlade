package com.vindicators.slashblade;

import com.mojang.logging.LogUtils;
import mods.flammpfeil.slashblade.compat.playerAnim.PlayerAnimationOverrider;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.resources.ResourceLocation;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.mrqx.sbr_core.animation.VanillaConvertedVmdAnimation;
import net.mrqx.sbr_core.client.ClientAnimations;

import java.util.Map;
import java.util.function.Supplier;

@Mod.EventBusSubscriber(modid = VindicatorsSlashBlade.MODID, value = Dist.CLIENT)
public final class BladeAnimationCompat {
    private static boolean initialized;

    @SubscribeEvent
    public static void onScreen(ScreenEvent.Opening event) {
        if (initialized || !(event.getNewScreen() instanceof TitleScreen)) return;
        initialized = true;
        try {
            Class<?> accessor = Class.forName("net.mrqx.sbr_core.mixin.compat.playeranimation.AccessorPlayerAnimationBase");
            Map<ResourceLocation, ?> source = PlayerAnimationOverrider.getInstance().getAnimation();
            var target = ClientAnimations.ANIMATION;
            int before = target.size();
            for (var entry : source.entrySet()) {
                if (target.containsKey(entry.getKey()) || !(entry.getValue() instanceof Supplier<?> factory)) continue;
                try {
                    Object animation = factory.get();
                    if (!accessor.isInstance(animation)) continue;
                    target.putIfAbsent(entry.getKey(), convert(accessor, animation));
                } catch (ReflectiveOperationException | RuntimeException | LinkageError ex) {
                    LogUtils.getLogger().warn("Cannot convert blade motion {}", entry.getKey(), ex);
                }
            }
            LogUtils.getLogger().info("VSB mob animations: {} existing, {} restored, {} source entries",
                    before, target.size() - before, source.size());
        } catch (ClassNotFoundException ignored) {
        } catch (RuntimeException | LinkageError ex) {
            LogUtils.getLogger().warn("Cannot initialize blade animation compatibility", ex);
        }
    }

    private static VanillaConvertedVmdAnimation convert(Class<?> api, Object motion) throws ReflectiveOperationException {
        return new VanillaConvertedVmdAnimation(
                (ResourceLocation) api.getMethod("sbr_core$getLoc").invoke(motion),
                (double) api.getMethod("sbr_core$getStart").invoke(motion),
                (double) api.getMethod("sbr_core$getEnd").invoke(motion),
                (boolean) api.getMethod("sbr_core$isLoop").invoke(motion))
                .setBlendArms((boolean) api.getMethod("sbr_core$isBlendArms").invoke(motion))
                .setBlendLegs((boolean) api.getMethod("sbr_core$isBlendLegs").invoke(motion));
    }
}

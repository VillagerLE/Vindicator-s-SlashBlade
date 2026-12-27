package com.vindicators.slashblade.mixin;

import com.vindicators.slashblade.BladerManager;
import mods.flammpfeil.slashblade.entity.IShootable;
import mods.flammpfeil.slashblade.util.TargetSelector;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Mixin(value = TargetSelector.class, priority = 2000)
public abstract class MixinTargetSelector {

    @Inject(method = "getTargettableEntitiesWithinAABB(Lnet/minecraft/world/level/Level;Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/phys/AABB;D)Ljava/util/List;", at = @At("RETURN"), remap = false)
    private static void vsb$processTargetList(Level world, LivingEntity attacker, AABB aabb, double reach, CallbackInfoReturnable<List<Entity>> cir) {
        if (!(attacker instanceof Mob)) {
            return;
        }
        vsb$filterTargetList(attacker, cir.getReturnValue());
    }

    @Inject(method = "getTargettableEntitiesWithinAABB(Lnet/minecraft/world/level/Level;DLnet/minecraft/world/entity/Entity;)Ljava/util/List;", at = @At("RETURN"), remap = false)
    private static void vsb$processShooterTargetList(Level world, double reach, Entity shooter, CallbackInfoReturnable<List<Entity>> cir) {
        if (!(shooter instanceof IShootable shootable)) {
            return;
        }
        if (!(shootable.getShooter() instanceof Mob owner)) {
            return;
        }
        vsb$filterTargetList(owner, cir.getReturnValue());
    }

    @Unique
    private static void vsb$filterTargetList(LivingEntity attacker, List<Entity> targetList) {
        if (targetList == null) {
            return;
        }
        targetList.removeIf(entity -> BladerManager.isFriendly(attacker, entity));
    }
}

package com.vindicators.slashblade.mixin;

import net.minecraft.world.entity.LivingEntity;
import net.mrqx.sbr_core.entity.ai.goal.SimpleSlashGoal;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(SimpleSlashGoal.class)
public abstract class MixinSimpleSlashGoal {

    @Inject(method = "getAttackReachSqr(Lnet/minecraft/world/entity/LivingEntity;)D", at = @At("RETURN"), cancellable = true)
    private void vsb$bladeReachSqr(LivingEntity target, CallbackInfoReturnable<Double> cir) {
        cir.setReturnValue(Double.MAX_VALUE);
    }
}

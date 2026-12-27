package com.vindicators.slashblade.mixin;

import com.vindicators.slashblade.BladerManager;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.targeting.TargetingConditions;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(TargetingConditions.class)
public abstract class MixinTargetingConditions {

    @Inject(method = "test(Lnet/minecraft/world/entity/LivingEntity;Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("HEAD"), cancellable = true)
    private void vsb$bladerTargetTest(LivingEntity attacker, LivingEntity target, CallbackInfoReturnable<Boolean> cir) {
        if (!(attacker instanceof Mob mob)) {
            return;
        }
        if (mob.getTarget() != target) {
            return;
        }
        if (!BladerManager.isBlader(mob)) {
            return;
        }
        if (BladerManager.isFriendly(mob, target)) {
            cir.setReturnValue(false);
        } else {
            cir.setReturnValue(target != mob && target.canBeSeenByAnyone());
        }
    }
}

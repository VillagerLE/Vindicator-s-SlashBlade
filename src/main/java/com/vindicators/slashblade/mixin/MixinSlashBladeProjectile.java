package com.vindicators.slashblade.mixin;

import mods.flammpfeil.slashblade.entity.Projectile;
import net.minecraft.world.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(Projectile.class)
public abstract class MixinSlashBladeProjectile {
    @Inject(method = "getOwner", at = @At("RETURN"), cancellable = true)
    private void vsb$fixSelfOwner(CallbackInfoReturnable<Entity> cir) {
        if (cir.getReturnValue() == (Entity) (Object) this) {
            cir.setReturnValue(null);
        }
    }
}

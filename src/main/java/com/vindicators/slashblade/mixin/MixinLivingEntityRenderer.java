package com.vindicators.slashblade.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.mojang.blaze3d.vertex.PoseStack;
import com.mojang.blaze3d.vertex.VertexConsumer;
import com.vindicators.slashblade.Config;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.renderer.MultiBufferSource;
import net.minecraft.client.renderer.entity.LivingEntityRenderer;
import net.minecraft.world.entity.LivingEntity;
import net.mrqx.sbr_core.animation.ISlashEntityAnimation;
import net.mrqx.sbr_core.client.animation.IClientEntityAnimation;
import net.mrqx.sbr_core.client.model.ISlashBladeEntityModel;
import net.mrqx.sbr_core.client.utils.ModelUtils;
import net.mrqx.sbr_core.entity.ISlashBladeEntity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(LivingEntityRenderer.class)
public abstract class MixinLivingEntityRenderer {
    @Inject(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At("HEAD"))
    private void vsb$updateTickDelta(LivingEntity entity, float entityYaw, float partialTicks, PoseStack poseStack, MultiBufferSource buffer, int packedLight, CallbackInfo ci) {
        if (!Config.USE_PLAYER_ANIMATOR.get()) {
            return;
        }
        if (entity instanceof ISlashBladeEntity slashBladeEntity) {
            ISlashEntityAnimation animation = slashBladeEntity.getCurrentAnimation();
            if (animation instanceof IClientEntityAnimation clientAnimation) {
                clientAnimation.setTickDelta(partialTicks);
            }
        }
    }

    @WrapOperation(method = "render(Lnet/minecraft/world/entity/LivingEntity;FFLcom/mojang/blaze3d/vertex/PoseStack;Lnet/minecraft/client/renderer/MultiBufferSource;I)V", at = @At(value = "INVOKE", target = "Lnet/minecraft/client/model/EntityModel;renderToBuffer(Lcom/mojang/blaze3d/vertex/PoseStack;Lcom/mojang/blaze3d/vertex/VertexConsumer;III)V"))
    @SuppressWarnings({"rawtypes", "unchecked"})
    private void vsb$renderWithBodyPose(EntityModel model, PoseStack poseStack, VertexConsumer buffer, int packedLight, int packedOverlay, int color, Operation<Void> original) {
        if (Config.USE_PLAYER_ANIMATOR.get() && model instanceof ISlashBladeEntityModel slashModel) {
            ModelUtils.processSlashModel(poseStack, slashModel, ps -> original.call(model, ps, buffer, packedLight, packedOverlay, color));
        } else {
            original.call(model, poseStack, buffer, packedLight, packedOverlay, color);
        }
    }
}

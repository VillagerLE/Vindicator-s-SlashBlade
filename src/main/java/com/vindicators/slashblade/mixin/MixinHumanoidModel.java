package com.vindicators.slashblade.mixin;

import com.vindicators.slashblade.Config;
import com.vindicators.slashblade.client.BladerAnimationUtils;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import net.mrqx.sbr_core.client.model.BodyPose;
import net.mrqx.sbr_core.client.model.ISlashBladeEntityModel;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

import java.util.HashMap;
import java.util.Map;

@Mixin(HumanoidModel.class)
public abstract class MixinHumanoidModel implements ISlashBladeEntityModel {
    @Unique
    private final Map<ModelPart, String> vsb$partMap = new HashMap<>();
    @Unique
    private final BodyPose vsb$bodyPose = new BodyPose();
    @Unique
    private ModelPart vsb$body;

    @Inject(method = "setupAnim", at = @At("HEAD"))
    private void vsb$resetPose(LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        HumanoidModel<?> model = (HumanoidModel<?>) (Object) this;
        if (this.vsb$body == null) {
            this.vsb$body = model.body;
            this.vsb$partMap.put(model.head, "head");
            this.vsb$partMap.put(model.leftArm, "left arm");
            this.vsb$partMap.put(model.rightArm, "right arm");
            this.vsb$partMap.put(model.leftLeg, "left leg");
            this.vsb$partMap.put(model.rightLeg, "right leg");
            this.vsb$partMap.put(model.body, "torso");
        }
        model.head.getAllParts().forEach(ModelPart::resetPose);
        model.body.getAllParts().forEach(ModelPart::resetPose);
        model.leftArm.getAllParts().forEach(ModelPart::resetPose);
        model.rightArm.getAllParts().forEach(ModelPart::resetPose);
        model.leftLeg.getAllParts().forEach(ModelPart::resetPose);
        model.rightLeg.getAllParts().forEach(ModelPart::resetPose);
    }

    @Inject(method = "setupAnim", at = @At("TAIL"))
    private void vsb$applyAnimation(LivingEntity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        if (!Config.USE_PLAYER_ANIMATOR.get()) {
            return;
        }
        BladerAnimationUtils.processAnimation(entity, (EntityModel<?>) (Object) this);
    }

    @Override
    public ModelPart getBody() {
        return this.vsb$body;
    }

    @Override
    public BodyPose getBodyPose() {
        return this.vsb$bodyPose;
    }

    @Override
    public Map<ModelPart, String> getPartMap() {
        return this.vsb$partMap;
    }
}

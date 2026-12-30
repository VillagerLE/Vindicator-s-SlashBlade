package com.vindicators.slashblade.mixin;

import com.vindicators.slashblade.Config;
import com.vindicators.slashblade.client.BladerAnimationUtils;
import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.VillagerModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.Entity;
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

@Mixin(VillagerModel.class)
public abstract class MixinVillagerModel implements ISlashBladeEntityModel {
    @Unique
    private final Map<ModelPart, String> vsb$partMap = new HashMap<>();
    @Unique
    private final BodyPose vsb$bodyPose = new BodyPose();
    @Unique
    private ModelPart vsb$root;
    @Unique
    private ModelPart vsb$body;

    @Inject(method = "<init>(Lnet/minecraft/client/model/geom/ModelPart;)V", at = @At("TAIL"))
    private void vsb$init(ModelPart root, CallbackInfo ci) {
        this.vsb$root = root;
        ModelPart head = root.getChild("head");
        ModelPart body = root.getChild("body");
        ModelPart arms = root.getChild("arms");
        ModelPart rightLeg = root.getChild("right_leg");
        ModelPart leftLeg = root.getChild("left_leg");

        this.vsb$body = body;
        this.vsb$partMap.put(head, "head");
        this.vsb$partMap.put(body, "torso");
        this.vsb$partMap.put(arms, "body");
        this.vsb$partMap.put(rightLeg, "right leg");
        this.vsb$partMap.put(leftLeg, "left leg");
    }

    @Inject(method = "setupAnim", at = @At("HEAD"))
    private void vsb$resetPose(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        if (this.vsb$root != null) {
            this.vsb$root.getAllParts().forEach(ModelPart::resetPose);
        }
    }

    @Inject(method = "setupAnim", at = @At("TAIL"))
    private void vsb$applyAnimation(Entity entity, float limbSwing, float limbSwingAmount, float ageInTicks, float netHeadYaw, float headPitch, CallbackInfo ci) {
        if (!Config.USE_PLAYER_ANIMATOR.get()) {
            return;
        }
        if (entity instanceof LivingEntity living) {
            BladerAnimationUtils.processAnimation(living, (EntityModel<?>) (Object) this);
        }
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

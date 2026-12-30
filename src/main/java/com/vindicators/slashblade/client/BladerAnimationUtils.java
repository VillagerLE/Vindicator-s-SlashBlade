package com.vindicators.slashblade.client;

import net.minecraft.client.model.EntityModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.ModelPart;
import net.minecraft.world.entity.LivingEntity;
import net.mrqx.sbr_core.animation.ISlashEntityAnimation;
import net.mrqx.sbr_core.client.animation.IClientEntityAnimation;
import net.mrqx.sbr_core.client.model.ISlashBladeEntityModel;
import net.mrqx.sbr_core.entity.ISlashBladeEntity;
import org.joml.Vector3f;

import java.util.Map;

public final class BladerAnimationUtils {
    private static final Vector3f vsb$bodyRot = new Vector3f();

    private BladerAnimationUtils() {
    }

    public static void processAnimation(LivingEntity entity, EntityModel<?> model) {
        if (!(entity instanceof ISlashBladeEntity slashEntity) || !(model instanceof ISlashBladeEntityModel slashModel)) {
            return;
        }
        ISlashEntityAnimation rawAnimation = slashEntity.getCurrentAnimation();
        if (rawAnimation instanceof IClientEntityAnimation animation && animation.isActive()) {
            ModelPart body = slashModel.getBody();
            vsb$bodyRot.set(body.xRot, body.yRot, body.zRot);
            animation.updateBodyPose(vsb$bodyRot, slashModel.getBodyPose());
            ModelPart humanoidHat = model instanceof HumanoidModel<?> humanoid ? humanoid.hat : null;
            for (Map.Entry<ModelPart, String> entry : slashModel.getPartMap().entrySet()) {
                ModelPart part = entry.getKey();
                if (part == humanoidHat) {
                    continue;
                }
                animation.updatePart(entry.getValue(), part);
            }
            if (humanoidHat != null) {
                humanoidHat.copyFrom(((HumanoidModel<?>) model).head);
            }
        } else {
            slashModel.getBodyPose().reset();
        }
    }
}

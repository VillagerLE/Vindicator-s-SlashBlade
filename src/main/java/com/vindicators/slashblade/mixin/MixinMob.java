package com.vindicators.slashblade.mixin;

import com.vindicators.slashblade.BladerLevelSettings;
import com.vindicators.slashblade.BladerManager;
import com.vindicators.slashblade.Config;
import mods.flammpfeil.slashblade.capability.slashblade.CapabilitySlashBlade;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import mods.flammpfeil.slashblade.util.TargetSelector;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.AttributeSupplier;
import net.minecraft.world.entity.ai.goal.GoalSelector;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.ForgeMod;
import net.mrqx.sbr_core.animation.VanillaConvertedVmdAnimation;
import net.mrqx.sbr_core.entity.ISlashBladeEntity;
import net.mrqx.sbr_core.entity.ai.goal.SimpleMirageBladeGoal;
import net.mrqx.sbr_core.utils.JustSlashArtManager;
import net.mrqx.sbr_core.utils.SlashBladeAttackUtils;
import net.mrqx.sbr_core.utils.SlashBladeMovementUtils;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import javax.annotation.Nullable;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;

@Mixin(Mob.class)
public abstract class MixinMob implements ISlashBladeEntity, RangedAttackMob {

    @Unique
    @Nullable
    private VanillaConvertedVmdAnimation vsb$currentAnimation;

    @Unique
    @Nullable
    private GoalSelector vsb$extraGoalSelector;

    @Unique
    private boolean vsb$mirageBladeInit = false;

    @Unique
    private Mob vsb$self() {
        return (Mob) (Object) this;
    }

    // Do not let the vanilla equipment comparison swap a blade back for the dropped weapon.
    @Inject(method = "canReplaceCurrentItem", at = @At("HEAD"), cancellable = true)
    private void vsb$keepEquippedBlade(ItemStack candidate, ItemStack existing, CallbackInfoReturnable<Boolean> cir) {
        Mob mob = vsb$self();
        if (existing.getItem() instanceof ItemSlashBlade && mob instanceof PathfinderMob
                && Config.BLADE_PICKUP_RADIUS.get() > 0 && BladerManager.isBlader(mob)) {
            cir.setReturnValue(false);
        }
    }

    // Vanilla looting can silently destroy the old weapon before the pickup goal runs.
    @Inject(method = "pickUpItem", at = @At("HEAD"), cancellable = true)
    private void vsb$reserveBladeForPickupGoal(ItemEntity item, CallbackInfo ci) {
        Mob mob = vsb$self();
        if (item.getItem().getItem() instanceof ItemSlashBlade && mob instanceof PathfinderMob
                && Config.BLADE_PICKUP_RADIUS.get() > 0 && BladerManager.isBlader(mob)) {
            ci.cancel();
        }
    }

    @Override
    public void performRangedAttack(LivingEntity target, float velocity) {
    }

    @Inject(method = "createMobAttributes", at = @At("RETURN"))
    private static void vsb$addEntityReach(CallbackInfoReturnable<AttributeSupplier.Builder> cir) {
        cir.getReturnValue().add(ForgeMod.ENTITY_REACH.get());
    }

    @Override
    public void setCurrentAnimation(@Nullable VanillaConvertedVmdAnimation animation) {
        this.vsb$currentAnimation = animation;
        if (this.vsb$currentAnimation != null) {
            this.vsb$currentAnimation.play();
        }
    }

    @Override
    public @Nullable VanillaConvertedVmdAnimation getCurrentAnimation() {
        return this.vsb$currentAnimation;
    }

    @Override
    public boolean canProgressCombo(LivingEntity target, ResourceLocation current, ResourceLocation next) {
        return this.canUseCombo(next);
    }

    @Override
    public boolean canUseCombo(ResourceLocation combo) {
        return true;
    }

    @Override
    public Set<Class<? extends Entity>> getAttackableEntities() {
        return Set.of(LivingEntity.class);
    }

    @Override
    public List<Entity> processTargetList(Level world, LivingEntity attacker, AABB aabb, double reach, List<Entity> originalTargetList) {
        List<Entity> targetList = new ArrayList<>(originalTargetList);
        targetList.removeIf(entity -> BladerManager.isFriendly(attacker, entity));

        attacker.getMainHandItem().getCapability(CapabilitySlashBlade.BLADESTATE).ifPresent(state -> {
            Entity target = state.getTargetEntity(world);
            if (target != null) {
                targetList.add(target);
            }
        });
        if (attacker instanceof Mob mob && mob.getTarget() != null) {
            targetList.add(mob.getTarget());
        }
        return targetList;
    }

    @Override
    public boolean useUpperSlashJump() {
        return BladerLevelSettings.byLevel(BladerManager.getLevel(this.vsb$self().getType())).canUseUpperSlashJump();
    }

    @Inject(method = "isWithinMeleeAttackRange(Lnet/minecraft/world/entity/LivingEntity;)Z", at = @At("HEAD"), cancellable = true)
    private void vsb$bladeReach(LivingEntity entity, CallbackInfoReturnable<Boolean> cir) {
        Mob mob = this.vsb$self();
        if (mob.getMainHandItem().getCapability(CapabilitySlashBlade.BLADESTATE).isPresent()) {
            double reach = TargetSelector.getResolvedReach(mob);
            cir.setReturnValue(mob.distanceTo(entity) < reach * reach);
        }
    }

    @Inject(method = "tick", at = @At("TAIL"))
    private void vsb$tick(CallbackInfo ci) {
        Mob mob = this.vsb$self();

        if (mob.level().isClientSide()) {
            if (this.vsb$currentAnimation != null) {
                this.vsb$currentAnimation.tick();
                if (!this.vsb$currentAnimation.isActive() && this.vsb$currentAnimation.getCurrentTick() > 0) {
                    this.vsb$currentAnimation = null;
                }
            }
            return;
        }

        if (!BladerManager.isBlader(mob)) {
            return;
        }

        if (mob.getItemInHand(InteractionHand.MAIN_HAND).getItem() instanceof ItemSlashBlade) {
            mob.getItemInHand(InteractionHand.MAIN_HAND).inventoryTick(mob.level(), mob, 0, true);
        }

        CompoundTag data = mob.getPersistentData();
        int voidSlashCounter = data.getInt(SlashBladeAttackUtils.VOID_SLASH_COUNTER_KEY);
        if (voidSlashCounter > 0) {
            data.putInt(SlashBladeAttackUtils.VOID_SLASH_COUNTER_KEY, voidSlashCounter - 1);
        }

        BladerLevelSettings settings = BladerLevelSettings.byLevel(BladerManager.getLevel(mob.getType()));
        long justCooldown = JustSlashArtManager.getJustCooldown(mob);
        if (justCooldown > 0) {
            justCooldown -= settings.powerful() ? 2 : 1;
            JustSlashArtManager.setJustCooldown(mob, justCooldown);
            if (justCooldown <= 0) {
                JustSlashArtManager.resetJustCount(mob);
            }
        }

        LivingEntity target = mob.getTarget();
        if (target != null && target.isAlive()
                && mob.getItemInHand(InteractionHand.MAIN_HAND).getItem() instanceof ItemSlashBlade
                && Config.SHOW_ENDER_PARTICLES.get()) {
            SlashBladeMovementUtils.tickSlashBladeTrick(mob, target,
                    settings.canAirTrick(), settings.canTrickDown(), settings.canTrickDodge(), settings.powerful());
        }

        if (!this.vsb$mirageBladeInit && settings.canUseMirageBlade()) {
            this.vsb$mirageBladeInit = true;
            this.vsb$initMirageBlade(mob);
        }
        if (settings.canUseMirageBlade() && this.vsb$extraGoalSelector != null) {
            this.vsb$extraGoalSelector.tick();
        }
    }

    @Unique
    private void vsb$initMirageBlade(Mob mob) {
        if (this.vsb$extraGoalSelector == null) {
            this.vsb$extraGoalSelector = new GoalSelector(mob.level().getProfilerSupplier());
        }
        @SuppressWarnings({"rawtypes", "unchecked"})
        SimpleMirageBladeGoal goal = new SimpleMirageBladeGoal((PathfinderMob) mob, 1.0D, true, true, false, false, false);
        this.vsb$extraGoalSelector.addGoal(0, goal);
    }
}

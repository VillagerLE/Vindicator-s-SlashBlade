package com.vindicators.slashblade;

import com.vindicators.slashblade.mixin.ItemEntityAccessor;
import mods.flammpfeil.slashblade.item.ItemSlashBlade;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ProjectileWeaponItem;
import net.minecraft.world.level.pathfinder.Path;
import net.minecraftforge.event.ForgeEventFactory;

import java.util.Comparator;
import java.util.EnumSet;
import java.util.UUID;

final class BladePickupGoal extends Goal {
    private final PathfinderMob mob;
    private ItemEntity target;
    private Path path;
    private long nextScan;
    private long timeout;
    private long nextRepath;

    BladePickupGoal(PathfinderMob mob) {
        this.mob = mob;
        setFlags(EnumSet.of(Flag.MOVE));
    }

    private boolean canEquip() {
        ItemStack held = mob.getMainHandItem();
        if (held.isEmpty()) return Config.PICKUP_BLADE_EMPTY_HANDED.get();
        if (held.getItem() instanceof ItemSlashBlade || !Config.REPLACE_WEAPON_WITH_BLADE.get()) return false;
        return held.getItem() instanceof ProjectileWeaponItem
                || held.getAttributeModifiers(EquipmentSlot.MAINHAND).containsKey(Attributes.ATTACK_DAMAGE);
    }

    private boolean eligible(ItemEntity item, double radius) {
        if (!item.isAlive() || item.level() != mob.level() || item.hasPickUpDelay()
                || item.getItem().isEmpty() || !(item.getItem().getItem() instanceof ItemSlashBlade)
                || mob.distanceToSqr(item) > radius * radius) return false;
        UUID owner = ((ItemEntityAccessor) item).vsb$getTarget();
        return owner == null || owner.equals(mob.getUUID());
    }

    private boolean inReach(ItemEntity item) {
        return mob.getBoundingBox().inflate(1.0, 0.5, 1.0).intersects(item.getBoundingBox())
                && mob.hasLineOfSight(item);
    }

    @Override
    public boolean canUse() {
        long now = mob.level().getGameTime();
        if (now < nextScan) return false;
        nextScan = now + 10 + mob.getRandom().nextInt(6);
        double radius = Config.BLADE_PICKUP_RADIUS.get();
        if (radius <= 0 || !BladerManager.isBlader(mob) || !canEquip()
                || !ForgeEventFactory.getMobGriefingEvent(mob.level(), mob)) return false;

        var nearby = mob.level().getEntitiesOfClass(ItemEntity.class, mob.getBoundingBox().inflate(radius),
                item -> eligible(item, radius));
        nearby.sort(Comparator.comparingDouble(item -> mob.distanceToSqr(item)));
        for (ItemEntity item : nearby) {
            Path route = null;
            if (!inReach(item)) {
                route = mob.getNavigation().createPath(item, 0);
                if (route == null || !route.canReach()) continue;
            }
            target = item;
            path = route;
            return true;
        }
        return false;
    }

    @Override
    public void start() {
        long now = mob.level().getGameTime();
        timeout = now + 80 + (long) (mob.distanceTo(target) * 12);
        nextRepath = now + 10;
        if (path != null) mob.getNavigation().moveTo(path, 1.1);
    }

    @Override
    public boolean canContinueToUse() {
        double radius = Config.BLADE_PICKUP_RADIUS.get();
        return target != null && radius > 0 && mob.level().getGameTime() < timeout
                && BladerManager.isBlader(mob) && canEquip() && eligible(target, radius)
                && (!mob.getNavigation().isDone() || inReach(target));
    }

    @Override
    public void tick() {
        if (target == null) return;
        if (!inReach(target)) {
            long now = mob.level().getGameTime();
            if (now >= nextRepath) {
                nextRepath = now + 10;
                mob.getNavigation().moveTo(target, 1.1);
            }
            return;
        }
        // Recheck the live entity: another mob or a player may have taken it first.
        if (canContinueToUse() && ForgeEventFactory.getMobGriefingEvent(mob.level(), mob)) {
            exchange(target);
        }
        target = null;
    }

    private void exchange(ItemEntity item) {
        ItemStack old = mob.getMainHandItem();
        if (!old.isEmpty()) {
            ItemEntity dropped = new ItemEntity(mob.level(), mob.getX(), mob.getY() + 0.5, mob.getZ(), old.copy());
            dropped.setDefaultPickUpDelay();
            if (!mob.level().addFreshEntity(dropped)) return;
        }
        mob.stopUsingItem();
        mob.onItemPickup(item);
        mob.take(item, 1);
        ItemStack stack = item.getItem();
        mob.setItemSlot(EquipmentSlot.MAINHAND, stack.split(1));
        mob.setGuaranteedDrop(EquipmentSlot.MAINHAND);
        mob.setPersistenceRequired();
        if (stack.isEmpty()) item.discard();
        else item.setItem(stack.copy());
    }

    @Override
    public void stop() {
        mob.getNavigation().stop();
        target = null;
        path = null;
        nextScan = mob.level().getGameTime() + 20;
    }
}

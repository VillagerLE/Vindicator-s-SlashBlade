package com.vindicators.slashblade;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.raid.Raider;

public final class BladerManager {
    private BladerManager() {}

    public static boolean isBlader(Mob mob) {
        return BladeEquipmentService.ruleFor(mob.getType()) != null;
    }

    public static int getLevel(EntityType<?> type) {
        BladePools.Rule rule = BladeEquipmentService.ruleFor(type);
        return rule == null ? 1 : rule.aiLevel();
    }

    public static boolean isFriendly(LivingEntity attacker, Entity entity) {
        if (entity == attacker) {
            return true;
        }
        if (attacker instanceof Mob mob && mob.getTarget() == entity) {
            return false;
        }
        if (entity.getType() == attacker.getType()) {
            return true;
        }
        if (attacker.isAlliedTo(entity)) {
            return true;
        }
        if (entity instanceof LivingEntity living && isSameFaction(attacker, living)) {
            return true;
        }
        if (entity instanceof Player) {
            return !isHostileToPlayer(attacker);
        }
        return false;
    }

    private static boolean isSameFaction(LivingEntity attacker, LivingEntity entity) {
        if (isHostile(attacker) || isHostile(entity)) {
            return attacker instanceof Raider && entity instanceof Raider;
        }
        return true;
    }

    private static boolean isHostile(LivingEntity entity) {
        return entity instanceof Enemy || entity.getType().getCategory() == MobCategory.MONSTER;
    }

    private static boolean isHostileToPlayer(LivingEntity attacker) {
        if (isHostile(attacker)) {
            return true;
        }
        return attacker instanceof Mob mob && mob.getTarget() instanceof Player;
    }
}

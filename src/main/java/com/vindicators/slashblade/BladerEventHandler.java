package com.vindicators.slashblade;

import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.PathfinderMob;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.mrqx.sbr_core.entity.ai.goal.SimpleSlashGoal;

@EventBusSubscriber(modid = VindicatorsSlashBlade.MODID)
public final class BladerEventHandler {
    private static final String BORN_WITH_BLADE_GRANTED = "vindicators_slash_blade:born_with_blade_granted";

    private BladerEventHandler() {
    }

    @SubscribeEvent
    public static void onEntityJoin(EntityJoinLevelEvent event) {
        if (event.getLevel().isClientSide()) {
            return;
        }
        Entity entity = event.getEntity();
        if (!(entity instanceof PathfinderMob mob)) {
            return;
        }

        BladePools.Rule rule = BladeEquipmentService.ruleFor(mob.getType());
        if (rule == null) return;
        refreshGoals(mob, rule);
        if (!event.loadedFromDisk() && !mob.getPersistentData().getBoolean(BORN_WITH_BLADE_GRANTED)) {
            BladeEquipmentService.equip(mob, rule);
            mob.getPersistentData().putBoolean(BORN_WITH_BLADE_GRANTED, true);
        }
    }

    static void refreshGoals(PathfinderMob mob, BladePools.Rule rule) {
        var owned = mob.goalSelector.getAvailableGoals().stream().map(wrapper -> wrapper.getGoal())
                .filter(goal -> goal instanceof BladePickupGoal || goal instanceof BladerSlashGoal).toList();
        owned.forEach(mob.goalSelector::removeGoal);
        if (rule != null) {
            mob.goalSelector.addGoal(0, new BladePickupGoal(mob));
            mob.goalSelector.addGoal(0, new BladerSlashGoal(mob, BladerLevelSettings.byLevel(rule.aiLevel())));
        }
    }

    @SuppressWarnings({"rawtypes", "unchecked"})
    private static final class BladerSlashGoal extends SimpleSlashGoal {
        BladerSlashGoal(PathfinderMob mob, BladerLevelSettings settings) {
            super(mob, 1.0D, settings.attackCooldown(), true,
                    settings.canRapidSlash(), settings.preferAirAttack(), settings.canVoidSlash(),
                    settings.canDoSlashArts(), settings.canDoJustSlashArts(), settings.powerful());
        }
    }
}

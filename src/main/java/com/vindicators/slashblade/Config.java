package com.vindicators.slashblade;

import net.neoforged.neoforge.common.ModConfigSpec;

public final class Config {
    private static final ModConfigSpec.Builder BUILDER = new ModConfigSpec.Builder();

    public static final ModConfigSpec.DoubleValue BLADE_PICKUP_RADIUS = BUILDER
            .comment("拔刀剑使用者主动寻找地面拔刀剑的半径（格）。0 关闭主动拾取。")
            .defineInRange("bladePickupRadius", 10.0, 0.0, 64.0);

    public static final ModConfigSpec.BooleanValue PICKUP_BLADE_EMPTY_HANDED = BUILDER
            .comment("允许拔刀白名单生物主手为空时主动拾取拔刀剑。")
            .define("pickupBladeEmptyHanded", true);

    public static final ModConfigSpec.BooleanValue REPLACE_WEAPON_WITH_BLADE = BUILDER
            .comment("允许拔刀白名单生物丢出原主手武器并换上拔刀剑。与空手拾取独立。")
            .define("replaceWeaponWithBlade", false);

    public static final ModConfigSpec.DoubleValue BLADE_DROP_CHANCE = BUILDER
            .defineInRange("bladeDropChance", 0.0, 0.0, 1.0);

    public static final ModConfigSpec.BooleanValue SHOW_ENDER_PARTICLES = BUILDER
            .define("showEnderParticles", true);

    public static final ModConfigSpec.BooleanValue USE_PLAYER_ANIMATOR = BUILDER
            .define("usePlayerAnimator", true);

    static final ModConfigSpec SPEC = BUILDER.build();

    private Config() {
    }
}

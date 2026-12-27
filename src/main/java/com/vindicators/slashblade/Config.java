package com.vindicators.slashblade;

import net.minecraftforge.common.ForgeConfigSpec;

public final class Config {
    private static final ForgeConfigSpec.Builder BUILDER = new ForgeConfigSpec.Builder();

    public static final ForgeConfigSpec.DoubleValue BLADE_PICKUP_RADIUS = BUILDER
            .comment("拔刀剑使用者主动寻找地面拔刀剑的半径（格）。0 关闭主动拾取。")
            .defineInRange("bladePickupRadius", 10.0, 0.0, 64.0);

    public static final ForgeConfigSpec.BooleanValue PICKUP_BLADE_EMPTY_HANDED = BUILDER
            .comment("允许拔刀白名单生物主手为空时主动拾取拔刀剑。")
            .define("pickupBladeEmptyHanded", true);

    public static final ForgeConfigSpec.BooleanValue REPLACE_WEAPON_WITH_BLADE = BUILDER
            .comment("允许拔刀白名单生物丢出原主手武器并换上拔刀剑。与空手拾取独立。")
            .define("replaceWeaponWithBlade", false);

    public static final ForgeConfigSpec.DoubleValue BLADE_DROP_CHANCE = BUILDER
            .comment("拔刀剑掉落概率。0 为从不掉落，1 为必定掉落。")
            .defineInRange("bladeDropChance", 0.0, 0.0, 1.0);

    public static final ForgeConfigSpec.BooleanValue SHOW_ENDER_PARTICLES = BUILDER
            .comment("是否显示拔刀剑技巧的末影粒子效果。")
            .define("showEnderParticles", true);

    public static final ForgeConfigSpec.BooleanValue USE_PLAYER_ANIMATOR = BUILDER
            .comment("是否使用 Player Animator 播放挥刀动作动画。")
            .define("usePlayerAnimator", true);

    static final ForgeConfigSpec SPEC = BUILDER.build();

    private Config() {
    }
}

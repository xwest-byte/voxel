package com.voxelstrike;

import net.minecraftforge.common.ForgeConfigSpec;

public final class VSConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.BooleanValue BLOCK_DAMAGE;
    public static final ForgeConfigSpec.DoubleValue POWER_MULT;
    public static final ForgeConfigSpec.IntValue MAX_RANGE;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        BLOCK_DAMAGE = b.comment("Взрывы разрушают блоки / Explosions destroy blocks")
                .define("blockDamage", true);
        POWER_MULT = b.comment("Множитель мощности взрывов / Explosion power multiplier")
                .defineInRange("powerMultiplier", 1.0D, 0.1D, 5.0D);
        MAX_RANGE = b.comment("Максимальная дальность полёта, блоков / Max flight range in blocks")
                .defineInRange("maxRange", 1500, 100, 10000);
        SPEC = b.build();
    }

    private VSConfig() {}
}

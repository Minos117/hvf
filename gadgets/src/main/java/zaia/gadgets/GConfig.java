package zaia.gadgets;

import net.minecraftforge.common.ForgeConfigSpec;

public final class GConfig {
    public static final ForgeConfigSpec SPEC;
    public static final ForgeConfigSpec.IntValue CORE_CAP, INF_OUT, GEN_OUT, CHARGE_RATE, BAT_CAP, IDLE_DRAIN, SHOT_COST, RANGE, AMMO_PER_ITEM;
    public static final ForgeConfigSpec.DoubleValue RECHARGE_PENALTY, MIN_CAP;

    static {
        ForgeConfigSpec.Builder b = new ForgeConfigSpec.Builder();
        b.push("fusion");
        CORE_CAP = b.comment("Energy (FE) stored in a brand-new Fusion Core").defineInRange("coreCapacity", 1_200_000, 1000, 100_000_000);
        INF_OUT = b.comment("FE per tick the Infinity Generator offers to each machine or cable around it").defineInRange("infinityOutput", 20000, 1, 1_000_000_000);
        GEN_OUT = b.comment("FE per tick the generator produces at most").defineInRange("generatorOutput", 60, 1, 100_000);
        CHARGE_RATE = b.comment("FE per tick the charging station moves into an item").defineInRange("chargeRate", 400, 1, 100_000);
        RECHARGE_PENALTY = b.comment("A core that is recharged after running empty loses this fraction of its maximum capacity").defineInRange("rechargePenalty", 0.15, 0.0, 1.0);
        MIN_CAP = b.comment("A core never drops below this fraction of its original capacity").defineInRange("minCapacity", 0.10, 0.0, 1.0);
        b.pop();
        b.push("drone");
        BAT_CAP = b.comment("FE in a full drone battery").defineInRange("batteryCapacity", 40_000, 100, 10_000_000);
        IDLE_DRAIN = b.comment("FE per tick the drone uses while flying").defineInRange("idleDrain", 2, 0, 1000);
        SHOT_COST = b.comment("extra FE per shot").defineInRange("shotCost", 120, 0, 10_000);
        RANGE = b.comment("target search range in blocks").defineInRange("range", 16, 4, 64);
        AMMO_PER_ITEM = b.comment("shots one ammo item gives").defineInRange("shotsPerAmmoItem", 1, 1, 1000);
        b.pop();
        SPEC = b.build();
    }

    private GConfig() { }
}

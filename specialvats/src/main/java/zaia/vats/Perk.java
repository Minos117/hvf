package zaia.vats;

/** 32 perks. Rank r needs level (r-1)*10. Each rank costs 1 point. The first 7 raise a SPECIAL stat (stat is capped at 10). */
public enum Perk {
    STR_UP("str_up", Special.STRENGTH), PER_UP("per_up", Special.PERCEPTION), END_UP("end_up", Special.ENDURANCE),
    CHA_UP("cha_up", Special.CHARISMA), INT_UP("int_up", Special.INTELLIGENCE), AGI_UP("agi_up", Special.AGILITY),
    LUK_UP("luk_up", Special.LUCK),
    TOUGHNESS("toughness", null), PLATING("plating", null), HEAVY_HITTER("heavy_hitter", null),
    SCHOLAR("scholar", null), HAGGLER("haggler", null), ACTION_BOY("action_boy", null),
    QUICK_RECOVERY("quick_recovery", null), SHARPSHOOTER("sharpshooter", null), CRITICAL_EYE("critical_eye", null),
    STEADY_AIM("steady_aim", null), CAPACITOR("capacitor", null), STONE_SKIN("stone_skin", null),
    // added later: always append at the end, ranks are saved by position
    LIFEGIVER("lifegiver", null), GUNSLINGER("gunslinger", null), FEATHERFALL("featherfall", null), BLAST_SHIELD("blast_shield", null),
    FIREPROOF("fireproof", null), FLEET_STEP("fleet_step", null), EVASION("evasion", null), VAMPIRE("vampire", null),
    EXECUTIONER("executioner", null), SECOND_WIND("second_wind", null), QUICK_HANDS("quick_hands", null), HEARTY_MEAL("hearty_meal", null), STRONG_BACK("strong_back", null);

    public static final int MAX_RANK = 3;
    public final String id;
    public final Special special;

    Perk(String id, Special s) { this.id = id; this.special = s; }

    public String key() { return "specialvats.perk." + id; }
    public String descKey() { return key() + ".desc"; }
    /** level needed to buy rank r (1-based) */
    public static int reqLevel(int rank) { return (rank - 1) * 10; }
}

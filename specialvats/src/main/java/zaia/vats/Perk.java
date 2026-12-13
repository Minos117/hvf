package zaia.vats;

/** 19 perks. Rank r needs level (r-1)*10. Each rank costs 1 point. The first 7 raise a SPECIAL stat (stat is capped at 10). */
public enum Perk {
    STR_UP("str_up", Special.STRENGTH), PER_UP("per_up", Special.PERCEPTION), END_UP("end_up", Special.ENDURANCE),
    CHA_UP("cha_up", Special.CHARISMA), INT_UP("int_up", Special.INTELLIGENCE), AGI_UP("agi_up", Special.AGILITY),
    LUK_UP("luk_up", Special.LUCK),
    TOUGHNESS("toughness", null), PLATING("plating", null), HEAVY_HITTER("heavy_hitter", null),
    SCHOLAR("scholar", null), HAGGLER("haggler", null), ACTION_BOY("action_boy", null),
    QUICK_RECOVERY("quick_recovery", null), SHARPSHOOTER("sharpshooter", null), CRITICAL_EYE("critical_eye", null),
    STEADY_AIM("steady_aim", null), CAPACITOR("capacitor", null), STONE_SKIN("stone_skin", null);

    public static final int MAX_RANK = 3;
    public final String id;
    public final Special special;

    Perk(String id, Special s) { this.id = id; this.special = s; }

    public String key() { return "specialvats.perk." + id; }
    public String descKey() { return key() + ".desc"; }
    /** level needed to buy rank r (1-based) */
    public static int reqLevel(int rank) { return (rank - 1) * 10; }
}

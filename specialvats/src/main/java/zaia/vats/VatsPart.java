package zaia.vats;

public enum VatsPart {
    HEAD(0.92), TORSO(0.62), ARMS(0.70), LEGS(0.22);

    /** aim height as a fraction of the target's height */
    public final double frac;
    VatsPart(double f) { frac = f; }
    public String key() { return "specialvats.part." + name().toLowerCase(); }
    public static VatsPart of(int i) { return values()[Math.floorMod(i, values().length)]; }
}

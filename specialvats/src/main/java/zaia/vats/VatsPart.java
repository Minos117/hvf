package zaia.vats;

import net.minecraft.util.Mth;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.phys.Vec3;

/** Six body parts like Fallout 4: head, torso, left/right arm, left/right leg (left/right are the target's own sides). */
public enum VatsPart {
    HEAD(0.90, 0), TORSO(0.62, 0), LARM(0.64, -1), RARM(0.64, 1), LLEG(0.24, -1), RLEG(0.24, 1);

    /** aim height as a fraction of the target's height */
    public final double frac;
    /** sideways offset: -1 = target's left, +1 = right */
    public final int side;
    VatsPart(double f, int s) { frac = f; side = s; }

    public boolean arm() { return this == LARM || this == RARM; }
    public boolean leg() { return this == LLEG || this == RLEG; }
    public String key() { return "specialvats.part." + name().toLowerCase(); }
    public static VatsPart of(int i) { return values()[Math.floorMod(i, values().length)]; }

    /** low and wide bodies (spider, pig, cow, wolf, horse...) are laid out front legs / back legs instead of arms / legs */
    public static boolean quad(LivingEntity t) { return t.getBbHeight() < t.getBbWidth() * 1.6; }

    /** world position of this part on the target (pt = partial tick, 1 on the server) */
    public Vec3 point(LivingEntity t, float pt) {
        double w = t.getBbWidth(), h = t.getBbHeight(), fr, fwd = 0, sd = 0;
        if (quad(t)) {
            switch (this) {
                case HEAD -> { fr = 0.62; fwd = 0.42; }
                case TORSO -> fr = 0.55;
                case LARM, RARM -> { fr = 0.2; fwd = 0.28; sd = side * 0.28; }
                default -> { fr = 0.2; fwd = -0.28; sd = side * 0.28; }
            }
        } else { fr = frac; sd = side * 0.38; }
        Vec3 p = t.getPosition(pt).add(0, h * fr, 0);
        if (fwd == 0 && sd == 0) return p;
        double a = Math.toRadians(Mth.rotLerp(pt, t.yBodyRotO, t.yBodyRot));
        return p.add(-Math.sin(a) * w * fwd - Math.cos(a) * w * sd, 0, Math.cos(a) * w * fwd - Math.sin(a) * w * sd);
    }

    /** half width and half height of this part's box */
    public double[] half(LivingEntity t) {
        double w = t.getBbWidth(), h = t.getBbHeight();
        if (quad(t)) return switch (this) {
            case HEAD -> new double[]{w * 0.2, h * 0.2};
            case TORSO -> new double[]{w * 0.3, h * 0.22};
            default -> new double[]{w * 0.1, h * 0.2};
        };
        return switch (this) {
            case HEAD -> new double[]{w * 0.30, h * 0.09};
            case TORSO -> new double[]{w * 0.40, h * 0.17};
            case LARM, RARM -> new double[]{w * 0.13, h * 0.17};
            default -> new double[]{w * 0.15, h * 0.24};
        };
    }
}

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

    /** world position of this part on the target (pt = partial tick, 1 on the server) */
    public Vec3 point(LivingEntity t, float pt) {
        Vec3 p = t.getPosition(pt).add(0, t.getBbHeight() * frac, 0);
        if (side == 0) return p;
        double a = Math.toRadians(Mth.rotLerp(pt, t.yBodyRotO, t.yBodyRot));
        double off = side * t.getBbWidth() * 0.38;
        return p.add(-Math.cos(a) * off, 0, -Math.sin(a) * off);
    }
}

package zaia.pokeball;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.fml.ModList;
import net.minecraftforge.registries.ForgeRegistries;

import java.lang.reflect.Method;
import java.util.EnumSet;
import java.util.Map;
import java.util.Optional;
import java.util.WeakHashMap;

/**
 * TACZ guns for allies, read through reflection so this mod also runs without TACZ.
 * Shooting works like the ZAIA drone: instant hit, damage and fire rate taken from the gun, one ammo used per shot.
 */
public final class Guns {
    public static final int AMMO_SLOTS = 1;
    private static final String KEY = "zaiaAmmo";
    private static final Map<Mob, SimpleContainer> BAGS = new WeakHashMap<>();

    // ---- ammo bag kept in the mob's ForgeData, one live container per mob ----
    public static SimpleContainer bag(Mob m) {
        return BAGS.computeIfAbsent(m, mob -> {
            SimpleContainer c = new SimpleContainer(AMMO_SLOTS);
            ListTag l = mob.getPersistentData().getList(KEY, 10);
            for (int i = 0; i < l.size() && i < AMMO_SLOTS; i++) c.setItem(i, ItemStack.of(l.getCompound(i)));
            c.addListener(cc -> save(mob, (SimpleContainer) cc));
            return c;
        });
    }
    private static void save(Mob m, SimpleContainer c) {
        ListTag l = new ListTag();
        for (int i = 0; i < c.getContainerSize(); i++) l.add(c.getItem(i).save(new CompoundTag()));
        m.getPersistentData().put(KEY, l);
    }

    // ---- TACZ through reflection ----
    private static boolean tried, ok;
    private static Method curAmmo, redAmmo, displayId, sendSound, ammoOf;
    private static Object shoot3p;
    private static Method getIGun, getGunId, getIndex, bulletData, gunData, dmg, pellets, rpm, ammoOfGun, boxOfGun, boxCount, boxSetCount, boxCreative, boxAllCreative;
    private static Class<?> iAmmo, iAmmoBox;

    private static Method find(Class<?> c, String n, int args) {
        for (Method m : c.getMethods()) if (m.getName().equals(n) && m.getParameterCount() == args) return m;
        return null;
    }
    private static boolean init() {
        if (tried) return ok;
        tried = true;
        if (!ModList.get().isLoaded("tacz")) return false;
        try {
            Class<?> ig = Class.forName("com.tacz.guns.api.item.IGun");
            getIGun = find(ig, "getIGunOrNull", 1);
            getGunId = find(ig, "getGunId", 1);
            getIndex = find(Class.forName("com.tacz.guns.api.TimelessAPI"), "getCommonGunIndex", 1);
            Class<?> idx = Class.forName("com.tacz.guns.resource.index.CommonGunIndex");
            bulletData = find(idx, "getBulletData", 0);
            gunData = find(idx, "getGunData", 0);
            dmg = find(bulletData.getReturnType(), "getDamageAmount", 0);
            pellets = find(bulletData.getReturnType(), "getBulletAmount", 0);
            rpm = find(gunData.getReturnType(), "getRoundsPerMinute", 0);
            iAmmo = Class.forName("com.tacz.guns.api.item.IAmmo");
            ammoOfGun = find(iAmmo, "isAmmoOfGun", 2);
            iAmmoBox = Class.forName("com.tacz.guns.api.item.IAmmoBox");
            boxOfGun = find(iAmmoBox, "isAmmoBoxOfGun", 2);
            boxCount = find(iAmmoBox, "getAmmoCount", 1);
            boxSetCount = find(iAmmoBox, "setAmmoCount", 2);
            boxCreative = find(iAmmoBox, "isCreative", 1);
            boxAllCreative = find(iAmmoBox, "isAllTypeCreative", 1);
            curAmmo = find(ig, "getCurrentAmmoCount", 1);
            redAmmo = find(ig, "reduceCurrentAmmoCount", 1);
            displayId = find(ig, "getGunDisplayId", 1);
            ammoOf = find(iAmmo, "isAmmoOfGun", 2);
            try {
                Class<?> sm = Class.forName("com.tacz.guns.sound.SoundManager");
                sendSound = find(sm, "sendSoundToNearby", 7);
                shoot3p = sm.getField("SHOOT_3P_SOUND").get(null);
            } catch (Throwable ignored) { }
            ok = getIGun != null && getIndex != null;
        } catch (Throwable e) { ok = false; }
        return ok;
    }

    public static boolean isGun(ItemStack s) {
        if (s.isEmpty() || !init()) return false;
        try { return getIGun.invoke(null, s) != null; } catch (Throwable e) { return false; }
    }
    private static Optional<?> index(ItemStack s) {
        try {
            Object g = getIGun.invoke(null, s);
            if (g == null) return Optional.empty();
            Object id = getGunId.invoke(g, s);
            return (Optional<?>) getIndex.invoke(null, id);
        } catch (Throwable e) { return Optional.empty(); }
    }
    static float damage(ItemStack gun) {
        return index(gun).map(i -> { try { Object b = bulletData.invoke(i); return ((Number) dmg.invoke(b)).floatValue() * Math.max(1, ((Number) pellets.invoke(b)).intValue()); } catch (Throwable e) { return 5f; } }).orElse(5f);
    }
    /** everything one shot of this gun does, read from its TACZ data */
    static Shot.Spec spec(ItemStack gun) {
        return index(gun).map(i -> {
            try {
                Object b = bulletData.invoke(i), g = gunData.invoke(i);
                Class<?> bc = b.getClass();
                float spread = 2f;
                try {
                    Class<?> it = Class.forName("com.tacz.guns.resource.pojo.data.gun.InaccuracyType");
                    @SuppressWarnings({"unchecked", "rawtypes"}) Object stand = Enum.valueOf((Class) it, "STAND");
                    spread = ((Number) g.getClass().getMethod("getInaccuracy", it).invoke(g, stand)).floatValue();
                } catch (Throwable ignored) { }
                float kb = num(b, "getKnockback"); int pierce = (int) num(b, "getPierce");
                boolean ign = false; int ignT = (int) num(b, "getIgniteEntityTime");
                try { Object ig = bc.getMethod("getIgnite").invoke(b); ign = ig != null && (Boolean) ig.getClass().getMethod("isIgniteEntity").invoke(ig); } catch (Throwable ignored) { }
                boolean ex = false, brk = false; float rad = 0;
                try {
                    Object e = bc.getMethod("getExplosionData").invoke(b);
                    if (e != null) { Class<?> ec = e.getClass();
                        ex = (Boolean) ec.getMethod("isExplode").invoke(e);
                        rad = ((Number) ec.getMethod("getRadius").invoke(e)).floatValue();
                        brk = (Boolean) ec.getMethod("isDestroyBlock").invoke(e); }
                } catch (Throwable ignored) { }
                return new Shot.Spec(((Number) dmg.invoke(b)).floatValue(), Math.max(1, ((Number) pellets.invoke(b)).intValue()), spread, kb, Math.max(0, pierce - 1), ex, rad, brk, ign, ignT);
            } catch (Throwable e) { return Shot.Spec.plain(5f); }
        }).orElse(Shot.Spec.plain(5f));
    }
    private static float num(Object o, String m) { try { return ((Number) o.getClass().getMethod(m).invoke(o)).floatValue(); } catch (Throwable e) { return 0; } }

    static int interval(ItemStack gun) {
        int r = index(gun).map(i -> { try { return ((Number) rpm.invoke(gunData.invoke(i))).intValue(); } catch (Throwable e) { return 300; } }).orElse(300);
        return Math.max(2, Math.round(1200f / Math.max(30, r)));
    }

    /** true when this stack can feed the gun */
    public static boolean isAmmoFor(ItemStack gun, ItemStack ammo) {
        if (ammo.isEmpty() || !init()) return false;
        try {
            Object it = ammo.getItem();
            if (iAmmoBox.isInstance(it) && boxOfGun != null) return (Boolean) boxOfGun.invoke(it, gun, ammo);
            if (iAmmo.isInstance(it) && ammoOf != null) return (Boolean) ammoOf.invoke(it, gun, ammo);
        } catch (Throwable ignored) { }
        return false;
    }
    /** the ammo slot takes ammo boxes and loose TACZ ammo */
    public static boolean isAnyAmmo(ItemStack s) {
        if (s.isEmpty() || !init()) return false;
        return iAmmoBox.isInstance(s.getItem()) || iAmmo.isInstance(s.getItem());
    }

    /** rounds already loaded in the gun's magazine */
    static int mag(ItemStack gun) {
        try { Object g = getIGun.invoke(null, gun); return g == null || curAmmo == null ? 0 : ((Number) curAmmo.invoke(g, gun)).intValue(); } catch (Throwable e) { return 0; }
    }

    /** panel text: 0 ready, 1 no ammo, 2 wrong ammo, 3 box empty, -1 no gun */
    public static int status(ItemStack gun, ItemStack ammo) {
        if (!isGun(gun)) return -1;
        if (mag(gun) > 0) return 0;
        if (ammo.isEmpty()) return 1;
        Object it = ammo.getItem();
        try { if (iAmmoBox.isInstance(it) && ((Boolean) boxAllCreative.invoke(it, ammo))) return 0; } catch (Throwable ignored) { }
        if (!isAmmoFor(gun, ammo)) return 2;
        try {
            if (iAmmoBox.isInstance(it) && !(Boolean) boxCreative.invoke(it, ammo) && ((Number) boxCount.invoke(it, ammo)).intValue() <= 0) return 3;
        } catch (Throwable ignored) { }
        return 0;
    }

    /** the gun's own TACZ shot sound heard by nearby players; false when TACZ can't play it */
    public static boolean gunSound(LivingEntity m, ItemStack gun) {
        if (sendSound == null || shoot3p == null || !init()) return false;
        try {
            Object g = getIGun.invoke(null, gun);
            if (g == null) return false;
            Object id = getGunId.invoke(g, gun);
            Object disp = displayId == null ? id : displayId.invoke(g, gun);
            sendSound.invoke(null, m, 64, id, disp, shoot3p, 0.9f, 0.95f + m.getRandom().nextFloat() * 0.1f);
            return true;
        } catch (Throwable e) { return false; }
    }

    /** takes one round; false when the bag has nothing for this gun */
    static boolean takeRound(Mob m, ItemStack gun, boolean really) {
        if (mag(gun) > 0) {
            if (really) try { redAmmo.invoke(getIGun.invoke(null, gun), gun); } catch (Throwable ignored) { }
            return true;
        }
        SimpleContainer c = bag(m);
        for (int i = 0; i < c.getContainerSize(); i++) {
            ItemStack a = c.getItem(i);
            Object it = a.getItem();
            try { if (!a.isEmpty() && iAmmoBox.isInstance(it) && (Boolean) boxAllCreative.invoke(it, a)) return true; } catch (Throwable ignored) { }
            if (!isAmmoFor(gun, a)) continue;
            try {
                if (iAmmoBox.isInstance(it)) {
                    if ((Boolean) boxAllCreative.invoke(it, a) || (Boolean) boxCreative.invoke(it, a)) return true;
                    int n = ((Number) boxCount.invoke(it, a)).intValue();
                    if (n <= 0) continue;
                    if (really) { boxSetCount.invoke(it, a, n - 1); c.setChanged(); }
                    return true;
                }
                if (iAmmo.isInstance(it)) { if (really) { a.shrink(1); c.setChanged(); } return true; }
            } catch (Throwable e) { continue; }
        }
        return false;
    }

    static boolean armed(Mob m) { ItemStack g = m.getMainHandItem(); return isGun(g) && takeRound(m, g, false); }

    /** keeps a good distance, aims and fires */
    static class Shoot extends Goal {
        private final Mob m;
        private int cool, seen;
        Shoot(Mob m) { this.m = m; setFlags(EnumSet.of(Flag.MOVE, Flag.LOOK)); }

        private LivingEntity t() { LivingEntity t = m.getTarget(); return t != null && t.isAlive() ? t : null; }
        private int wait;
        @Override public boolean canUse() { if (t() == null || ++wait < 3) return false; wait = 0; return armed(m); }
        @Override public boolean canContinueToUse() { return t() != null && isGun(m.getMainHandItem()) && m.distanceToSqr(t()) < 40 * 40; }
        @Override public boolean requiresUpdateEveryTick() { return true; }
        @Override public void stop() { m.getNavigation().stop(); }

        @Override public void tick() {
            LivingEntity t = t();
            if (t == null) return;
            double d = m.distanceToSqr(t);
            boolean see = m.getSensing().hasLineOfSight(t);
            seen = see ? seen + 1 : 0;
            m.getLookControl().setLookAt(t, 30f, 30f);
            if (m instanceof PathfinderMob) {
                if (!see || d > 14 * 14) m.getNavigation().moveTo(t, 1.1);
                else m.getNavigation().stop();
            }
            if (--cool > 0 || !see || seen < 5 || d > 32 * 32) return;
            ItemStack gun = m.getMainHandItem();
            if (!takeRound(m, gun, true)) return;
            cool = interval(gun);
            m.swing(InteractionHand.MAIN_HAND);
            if (m.level() instanceof ServerLevel sl) {
                Shot.fire(sl, m, m, gun, spec(gun), m.getEyePosition(), t, m.damageSources().mobAttack(m), m.damageSources().explosion(m, m),
                        x -> x == m || Ally.sameTeam(m, x));
                if (!gunSound(m, gun)) sl.playSound(null, m.getX(), m.getY(), m.getZ(), SoundEvents.FIREWORK_ROCKET_BLAST, SoundSource.HOSTILE, 1.2f, 1.6f + sl.random.nextFloat() * 0.2f);
            }
        }
    }

    static void equip(Mob m, ItemStack gun) {
        m.setItemSlot(EquipmentSlot.MAINHAND, gun);
        m.setDropChance(EquipmentSlot.MAINHAND, 2f);
    }

    private Guns() { }
}

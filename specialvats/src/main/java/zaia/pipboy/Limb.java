package zaia.pipboy;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.DamageTypeTags;
import net.minecraft.util.Mth;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.alchemy.Potions;
import net.minecraft.world.item.alchemy.PotionUtils;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDamageEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerWakeUpEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/** Fallout-4 style limb condition: six parts, 0..100 each. 0 = crippled. Server side logic + events. */
public final class Limb {
    public static final int HEAD = 0, TORSO = 1, LARM = 2, RARM = 3, LLEG = 4, RLEG = 5, N = 6;
    public static final String[] NAME = {"Head", "Torso", "Left arm", "Right arm", "Left leg", "Right leg"};
    private static final String TAG = "zaiaLimbs";
    private static final Map<UUID, float[]> SENT = new ConcurrentHashMap<>();
    private static final Map<UUID, ItemStack> USING = new ConcurrentHashMap<>();
    private static final UUID U_SPEED = UUID.fromString("5a1d0c10-0000-4000-8000-00000000a001"), U_ATK = UUID.fromString("5a1d0c10-0000-4000-8000-00000000a002"),
        U_ASPD = UUID.fromString("5a1d0c10-0000-4000-8000-00000000a003"), U_HP = UUID.fromString("5a1d0c10-0000-4000-8000-00000000a004");
    private static final Map<UUID, int[]> APPLIED = new ConcurrentHashMap<>();

    private Limb() { }

    // ---------------- storage ----------------
    public static float[] get(Player p) {
        float[] a = new float[N];
        CompoundTag root = p.getPersistentData();
        CompoundTag t = root.contains(Player.PERSISTED_NBT_TAG) ? root.getCompound(Player.PERSISTED_NBT_TAG) : new CompoundTag();
        CompoundTag l = t.getCompound(TAG);
        for (int i = 0; i < N; i++) a[i] = l.contains("p" + i) ? Mth.clamp(l.getFloat("p" + i), 0, 100) : 100;
        return a;
    }

    public static void set(Player p, float[] a) {
        CompoundTag root = p.getPersistentData();
        CompoundTag t = root.getCompound(Player.PERSISTED_NBT_TAG);
        CompoundTag l = new CompoundTag();
        for (int i = 0; i < N; i++) l.putFloat("p" + i, Mth.clamp(a[i], 0, 100));
        t.put(TAG, l);
        root.put(Player.PERSISTED_NBT_TAG, t);
    }

    public static boolean crippled(float v) { return v <= 0.01f; }

    // ---------------- damage ----------------
    private static void hit(float[] a, int part, float loss) { a[part] = Math.max(0, a[part] - loss); }

    @SubscribeEvent
    public void damage(LivingDamageEvent e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || p.isCreative() || p.isSpectator()) return;
        DamageSource s = e.getSource();
        float amt = e.getAmount();
        if (amt <= 0) return;
        float loss = amt * 4f;     // 5 damage = 20 % of one limb
        float[] a = get(p);
        var rnd = p.getRandom();
        if (s.is(DamageTypeTags.IS_FALL)) {
            hit(a, LLEG, loss); hit(a, RLEG, loss);
        } else if (s.is(DamageTypeTags.IS_EXPLOSION)) {
            for (int i = 1; i < N; i++) hit(a, i, loss * 0.6f);
        } else if (s.is(DamageTypeTags.IS_FIRE)) {
            hit(a, TORSO, loss * 0.6f); hit(a, LLEG, loss * 0.4f); hit(a, RLEG, loss * 0.4f);
        } else if (s.is(DamageTypeTags.BYPASSES_ARMOR) && s.getDirectEntity() == null) {
            // drowning, starving, magic, void...: the torso takes it (starving and drowning do nothing to limbs)
            if (s.is(net.minecraft.world.damagesource.DamageTypes.MAGIC) || s.is(net.minecraft.world.damagesource.DamageTypes.WITHER)) hit(a, TORSO, loss * 0.5f);
            else return;
        } else {
            Entity d = s.getDirectEntity();
            int part;
            if (d != null && d != s.getEntity()) {
                // projectile or bullet: where along the body it hit decides the part
                double f = (d.getY() - p.getY()) / Math.max(0.1, p.getBbHeight());
                double side = side(p, d);
                part = f > 0.80 ? HEAD : f > 0.45 ? (Math.abs(side) > 0.28 ? (side < 0 ? LARM : RARM) : TORSO) : (side < 0 ? LLEG : RLEG);
            } else {
                int r = rnd.nextInt(100);
                part = r < 12 ? HEAD : r < 52 ? TORSO : r < 62 ? LARM : r < 72 ? RARM : r < 86 ? LLEG : RLEG;
            }
            hit(a, part, loss * (part == HEAD ? 1.3f : 1f));
        }
        set(p, a);
    }

    private static double side(Player p, Entity d) {
        double a = Math.toRadians(p.yBodyRot);
        double dx = d.getX() - p.getX(), dz = d.getZ() - p.getZ();
        return dx * Math.cos(a) + dz * Math.sin(a);   // + = player's left, - = right (sign only used to pick a side)
    }

    // ---------------- cripple effects ----------------
    private static float sev(float v) { return crippled(v) ? 1f : v < 30f ? 0.3f : 0f; }

    private static void mod(Player p, Attribute at, UUID id, String n, double amt) {
        AttributeInstance i = p.getAttribute(at);
        if (i == null) return;
        i.removeModifier(id);
        if (amt != 0) i.addTransientModifier(new AttributeModifier(id, n, amt, AttributeModifier.Operation.MULTIPLY_TOTAL));
    }

    private static void apply(ServerPlayer p, float[] a) {
        double legs = sev(a[LLEG]) + sev(a[RLEG]), arms = sev(a[LARM]) + sev(a[RARM]), torso = sev(a[TORSO]);
        int[] sig = {(int) (legs * 10), (int) (arms * 10), (int) (torso * 10)};
        int[] old = APPLIED.get(p.getUUID());
        if (old != null && java.util.Arrays.equals(old, sig)) return;
        APPLIED.put(p.getUUID(), sig);
        mod(p, Attributes.MOVEMENT_SPEED, U_SPEED, "limb legs", -0.3 * legs);
        mod(p, Attributes.ATTACK_DAMAGE, U_ATK, "limb arms", -0.25 * arms);
        mod(p, Attributes.ATTACK_SPEED, U_ASPD, "limb arms", -0.15 * arms);
        mod(p, Attributes.MAX_HEALTH, U_HP, "limb torso", -0.3 * torso);
        if (p.getHealth() > p.getMaxHealth()) p.setHealth(p.getMaxHealth());
    }

    @SubscribeEvent
    public void jump(LivingEvent.LivingJumpEvent e) {
        if (!(e.getEntity() instanceof Player p)) return;
        float[] a = get(p);
        double s = sev(a[LLEG]) + sev(a[RLEG]);
        if (s > 0) { var m = p.getDeltaMovement(); p.setDeltaMovement(m.x, m.y * (1 - Math.min(0.8, 0.4 * s)), m.z); }
    }

    // ---------------- tick: effects, slow regeneration, sync ----------------
    @SubscribeEvent
    public void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % 10 != 0) return;
        float[] a = get(p);
        if (p.tickCount % 100 == 0 && p.getFoodData().getFoodLevel() >= 18) {
            boolean ch = false;
            for (int i = 0; i < N; i++) if (a[i] > 0 && a[i] < 100) { a[i] = Math.min(100, a[i] + 1); ch = true; }   // crippled parts do not heal by themselves
            if (ch) set(p, a);
        }
        if (crippled(a[HEAD]) && p.tickCount % 400 == 0) p.addEffect(new MobEffectInstance(MobEffects.CONFUSION, 100, 0, false, false, false));
        apply(p, a);
        float[] last = SENT.get(p.getUUID());
        if (last == null || !java.util.Arrays.equals(last, a)) { SENT.put(p.getUUID(), a.clone()); Net.limbs(p, a); }
    }

    @SubscribeEvent
    public void wake(PlayerWakeUpEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) healAll(p, 100, true);
    }

    @SubscribeEvent
    public void respawn(PlayerEvent.PlayerRespawnEvent e) {
        if (e.getEntity() instanceof ServerPlayer p) { healAll(p, 100, true); APPLIED.remove(p.getUUID()); }
    }

    @SubscribeEvent
    public void out(PlayerEvent.PlayerLoggedOutEvent e) { SENT.remove(e.getEntity().getUUID()); APPLIED.remove(e.getEntity().getUUID()); USING.remove(e.getEntity().getUUID()); }

    // ---------------- healing ----------------
    /** adds amount to every part; cure = also lifts crippled parts */
    public static void healAll(ServerPlayer p, float amt, boolean cure) {
        float[] a = get(p);
        for (int i = 0; i < N; i++) if (cure || a[i] > 0) a[i] = Math.min(100, a[i] + amt);
        set(p, a);
    }

    public static void healPart(ServerPlayer p, int part, float amt, boolean cure) {
        float[] a = get(p);
        if (cure || a[part] > 0) a[part] = Math.min(100, a[part] + amt);
        set(p, a);
    }

    /** spreads amount over the most hurt (not crippled) parts, worst first */
    public static void spread(ServerPlayer p, float amt) {
        float[] a = get(p);
        while (amt > 0.01f) {
            int w = -1;
            for (int i = 0; i < N; i++) if (a[i] > 0 && a[i] < 100 && (w < 0 || a[i] < a[w])) w = i;
            if (w < 0) break;
            float add = Math.min(amt, 100 - a[w]);
            a[w] += add; amt -= add;
        }
        set(p, a);
    }

    /** food, potions and so on also mend the body a little */
    @SubscribeEvent
    public void start(LivingEntityUseItemEvent.Start e) {
        if (e.getEntity() instanceof ServerPlayer p) USING.put(p.getUUID(), e.getItem().copy());
    }

    @SubscribeEvent
    public void finish(LivingEntityUseItemEvent.Finish e) {
        if (!(e.getEntity() instanceof ServerPlayer p)) return;
        ItemStack s = USING.remove(p.getUUID());
        if (s == null || s.isEmpty()) return;
        var it = s.getItem();
        if (it == Items.ENCHANTED_GOLDEN_APPLE) healAll(p, 100, true);
        else if (it == Items.GOLDEN_APPLE || it == Items.GOLDEN_CARROT) spread(p, it == Items.GOLDEN_APPLE ? 60 : 25);
        else if (it == Items.HONEY_BOTTLE) spread(p, 20);
        else if (it == Items.POTION) {
            var pot = PotionUtils.getPotion(s);
            if (pot == Potions.HEALING || pot == Potions.STRONG_HEALING) healAll(p, 60, pot == Potions.STRONG_HEALING);
            else if (pot == Potions.REGENERATION || pot == Potions.LONG_REGENERATION || pot == Potions.STRONG_REGENERATION) spread(p, 25);
        } else if (it.isEdible() && it.getFoodProperties(s, p) != null) spread(p, it.getFoodProperties(s, p).getNutrition() * 3f);
    }

    // ---------------- treatment items ----------------
    public static final int BANDAGE = 0, SPLINT = 1, POULTICE = 2, STIMPAK = 3, MEDKIT = 4;
    public static final String[] ITEM = {"bandage", "splint", "herbal_poultice", "stimpak", "medkit"};

    static boolean wants(int kind, float[] a, int part) {
        boolean cr = crippled(a[part]);
        return switch (kind) {
            case BANDAGE, POULTICE -> !cr && a[part] < 100;
            case SPLINT -> cr && part >= LARM;
            case STIMPAK -> a[part] < 100 && !cr;
            default -> a[part] < 100;
        };
    }

    /** the part an item goes to when it is used from the hotbar (-1 = nothing to treat) */
    public static int auto(int kind, float[] a) {
        int w = -1;
        if (kind == SPLINT) { for (int i = N - 1; i >= LARM; i--) if (crippled(a[i])) return i; return -1; }
        if (kind == STIMPAK) { for (int i = 0; i < N; i++) if (wants(kind, a, i)) return 0; return -1; }
        for (int i = 0; i < N; i++) if (wants(kind, a, i) && (w < 0 || a[i] < a[w])) w = i;
        return w;
    }

    public static void apply(ServerPlayer p, int kind, int part) {
        switch (kind) {
            case BANDAGE -> healPart(p, part, 30, false);
            case SPLINT -> healPart(p, part, 30, true);
            case POULTICE -> healPart(p, part, 50, false);
            case STIMPAK -> { healAll(p, 50, false); p.heal(6f); }
            default -> { healPart(p, part, 100, true); p.heal(10f); }
        }
        p.level().playSound(null, p.getX(), p.getY(), p.getZ(), kind == STIMPAK ? SoundEvents.BREWING_STAND_BREW : SoundEvents.WOOL_PLACE, SoundSource.PLAYERS, 1f, kind == SPLINT ? 0.8f : 1.2f);
    }

    /** Pip-Boy: treat this part with the first suitable item in the inventory */
    public static void treat(ServerPlayer p, int part) {
        if (part < 0 || part >= N) return;
        float[] a = get(p);
        boolean cr = crippled(a[part]);
        if (a[part] >= 100) { p.displayClientMessage(Component.translatable("pipboy.limb.fine"), true); return; }
        int[] order = cr ? new int[]{SPLINT, MEDKIT, SUPER} : new int[]{BANDAGE, POULTICE, STIMPAK, MEDKIT, SUPER};
        for (int k : order) {
            if (k != SUPER && !wants(k, a, part)) continue;
            var inv = p.getInventory();
            for (int i = 0; i < inv.getContainerSize(); i++) {
                ItemStack s = inv.getItem(i);
                if (s.isEmpty() || kindOf(s) != k) continue;
                if (k == SUPER) { healAll(p, 100, true); p.heal(16f); }
                else apply(p, k, part);
                if (!p.getAbilities().instabuild) s.shrink(1);
                return;
            }
        }
        p.displayClientMessage(Component.translatable(cr ? "pipboy.limb.needsplint" : "pipboy.limb.noitem"), true);
    }

    static final int SUPER = 9;

    static int kindOf(ItemStack s) {
        var it = s.getItem();
        if (it == PipBoy.BANDAGE.get()) return BANDAGE;
        if (it == PipBoy.SPLINT.get()) return SPLINT;
        if (it == PipBoy.POULTICE.get()) return POULTICE;
        if (it == PipBoy.STIMPAK.get()) return STIMPAK;
        if (it == PipBoy.MEDKIT.get()) return MEDKIT;
        if (it == PipBoy.SUPER_STIMPAK.get()) return SUPER;
        return -1;
    }
}

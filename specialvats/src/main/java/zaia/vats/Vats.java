package zaia.vats;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModList;

import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server side VATS. While a player is in VATS, mobs around them are slowed to a crawl. The queued shots are then fired
 * one by one with the player's TACZ gun (aim swing -> shot -> short pause), each costing AP.
 */
public class Vats {
    private static final int AIM = 14, POST = 10, MAX_QUEUE = 12, MAX_IDLE = 1200;
    public static final boolean TACZ = ModList.get() != null && ModList.get().isLoaded("tacz");

    private static final Set<UUID> ACTIVE = ConcurrentHashMap.newKeySet();
    private static final Map<UUID, Integer> SINCE = new ConcurrentHashMap<>();
    private static final Map<UUID, Seq> SEQ = new ConcurrentHashMap<>();
    /** last fired VATS shot per player: {target id, part, expire tick} so the bullet that lands later still counts */
    private static final Map<UUID, int[]> SHOT = new ConcurrentHashMap<>();

    private static final class Seq {
        final int[] t, part;
        int idx, state, wait, tries, reloads;
        Seq(int[] t, int[] part) { this.t = t; this.part = part; }
    }

    /** a TACZ gun, or a vanilla bow / crossbow, is in the main hand */
    public static boolean armed(ServerPlayer p) { return (TACZ && TaczHooks.holdsGun(p)) || VanillaShot.holds(p); }

    public static boolean active(Player p) { return ACTIVE.contains(p.getUUID()); }

    public static boolean executing(Player p) { return SEQ.containsKey(p.getUUID()); }

    /** current shot, valid for ~2 seconds after firing */
    public static int[] shot(Player p) {
        int[] s = SHOT.get(p.getUUID());
        return s != null && p.tickCount <= s[2] ? s : null;
    }

    public static void markShot(ServerPlayer p) {
        Seq s = SEQ.get(p.getUUID());
        if (s != null && s.idx < s.t.length) SHOT.put(p.getUUID(), new int[]{s.t[s.idx], s.part[s.idx], p.tickCount + 40});
    }

    public static void enter(ServerPlayer p) {
        SpecialData d = SpecialData.of(p);
        if (d == null || !d.locked) { fail(p, "specialvats.why.locked"); return; }
        if (!armed(p)) { fail(p, "specialvats.nogun"); return; }
        if (d.ap < d.vatsCost(VatsPart.TORSO)) { fail(p, "specialvats.noap"); return; }
        ACTIVE.add(p.getUUID());
        SINCE.put(p.getUUID(), p.tickCount);
    }

    private static void fail(ServerPlayer p, String key) {
        p.displayClientMessage(Component.translatable(key), true);
        Net.vatsEnd(p);
    }

    public static void exit(ServerPlayer p) {
        boolean was = ACTIVE.remove(p.getUUID());
        was |= SEQ.remove(p.getUUID()) != null;
        SINCE.remove(p.getUUID());
        thaw(p);
        if (was && TACZ && TaczHooks.holdsGun(p)) TaczHooks.unaim(p);
        if (was) Net.vatsEnd(p);
    }

    public static void exec(ServerPlayer p, int[] t, int[] part) {
        SpecialData d = SpecialData.of(p);
        if (d == null || !ACTIVE.contains(p.getUUID()) || t.length == 0 || t.length != part.length || t.length > MAX_QUEUE) { exit(p); return; }
        if (!armed(p)) { fail(p, "specialvats.nogun"); exit(p); return; }
        int total = 0;
        for (int i = 0; i < t.length; i++) {
            Entity e = p.level().getEntity(t[i]);
            if (!(e instanceof LivingEntity le) || !le.isAlive() || e instanceof Player || p.distanceTo(e) > d.vatsRange() + 2 || !p.hasLineOfSight(e)) { exit(p); return; }
            part[i] = VatsPart.of(part[i]).ordinal();
            total += d.vatsCost(VatsPart.of(part[i]));
        }
        if (d.ap < total) { p.displayClientMessage(Component.translatable("specialvats.noap"), true); exit(p); return; }
        SEQ.put(p.getUUID(), new Seq(t.clone(), part.clone()));
    }

    private static Vec3 aimPoint(LivingEntity t, VatsPart part) { return part.point(t, 1f); }

    private static float[] angles(ServerPlayer p, LivingEntity t, VatsPart part) {
        Vec3 d = aimPoint(t, part).subtract(p.getEyePosition());
        return new float[]{(float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z))), (float) Math.toDegrees(Math.atan2(-d.x, d.z))};
    }

    private static final java.util.Map<UUID, java.util.Set<Integer>> FROZEN = new java.util.HashMap<>();
    private static final String TAG = "vats_froze";

    /** time stops: every mob within 8 chunks has its AI switched off while VATS is on (put back on exit) */
    private static void freeze(ServerPlayer p, java.util.Set<Integer> set) {
        for (net.minecraft.world.entity.Mob m : p.level().getEntitiesOfClass(net.minecraft.world.entity.Mob.class, p.getBoundingBox().inflate(128), x -> x.isAlive())) {
            if (m.isNoAi() || set.contains(m.getId())) continue;
            m.setNoAi(true);
            m.getPersistentData().putBoolean(TAG, true);
            set.add(m.getId());
        }
    }

    private static void thaw(ServerPlayer p) {
        var set = FROZEN.remove(p.getUUID());
        if (set == null) return;
        for (int i : set) if (p.level().getEntity(i) instanceof net.minecraft.world.entity.Mob m && m.getPersistentData().getBoolean(TAG)) {
            m.setNoAi(false);
            m.getPersistentData().remove(TAG);
        }
    }

    /** a mob saved while frozen (server stopped mid-VATS) wakes up when it loads again */
    @SubscribeEvent
    public void joined(net.minecraftforge.event.entity.EntityJoinLevelEvent e) {
        if (e.getLevel().isClientSide() || !(e.getEntity() instanceof net.minecraft.world.entity.Mob m)) return;
        if (m.getPersistentData().getBoolean(TAG) && FROZEN.values().stream().noneMatch(x -> x.contains(m.getId()))) {
            m.setNoAi(false);
            m.getPersistentData().remove(TAG);
        }
    }

    @SubscribeEvent
    public void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        UUID id = p.getUUID();
        if (!ACTIVE.contains(id)) return;
        SpecialData d = SpecialData.of(p);
        Seq s = SEQ.get(id);
        if (d == null || !p.isAlive() || (s == null && p.tickCount - SINCE.getOrDefault(id, p.tickCount) > MAX_IDLE)) { exit(p); return; }

        if (p.tickCount % 5 == 0) freeze(p, FROZEN.computeIfAbsent(id, k -> new java.util.HashSet<>()));
        if (s == null) return;
        if (s.idx >= s.t.length) { exit(p); return; }
        if (!(p.level().getEntity(s.t[s.idx]) instanceof LivingEntity le) || !le.isAlive()) { s.idx++; s.state = 0; return; }
        VatsPart part = VatsPart.of(s.part[s.idx]);
        switch (s.state) {
            case 0 -> { Net.vatsStep(p, le.getId(), part.ordinal(), s.idx, s.t.length); s.wait = AIM; s.tries = 0; s.state = 1; }
            case 1 -> { face(p, le, part); if (--s.wait <= 0) s.state = 2; }
            case 2 -> {
                boolean continue_ = false;
                face(p, le, part);
                int cost = d.vatsCost(part);
                if (d.ap < cost) { p.displayClientMessage(Component.translatable("specialvats.noap"), true); exit(p); return; }
                float[] a = angles(p, le, part);
                // the hit chance is rolled here: a miss is aimed off-target on purpose, a hit is aimed dead centre
                boolean hit = p.getRandom().nextFloat() <= d.vatsHit(part, p.distanceTo(le));
                if (!hit) a[1] += (p.getRandom().nextBoolean() ? 1 : -1) * (2.5f + p.getRandom().nextFloat() * 3f);
                String r;
                boolean gun = TACZ && TaczHooks.holdsGun(p);
                if (gun) r = TaczHooks.fire(p, a[0], a[1]);
                else {
                    boolean[] spent = {false};
                    r = VanillaShot.fire(p, aimPoint(le, part), a[1], le.getId(), part.ordinal(), spent);
                    if (spent[0]) d.ap = Math.max(0, d.ap - cost);
                    if (r.equals("LOADED")) { s.state = 3; s.wait = 25; continue_ = true; }
                }
                if (continue_) return;
                p.displayClientMessage(Component.literal((hit ? "HIT " : "MISS ") + Math.round(d.vatsHit(part, p.distanceTo(le)) * 100) + "%  [" + r + "]"), true);
                if (r.equals("SUCCESS")) { s.idx++; s.state = 3; s.wait = POST; s.reloads = 0; }
                else if (gun && r.equals("NO_AMMO") && s.reloads < 1) {      // magazine empty: reload, then carry on with the queue
                    s.reloads++;
                    TaczHooks.reload(p);
                    s.state = 4; s.wait = 0;
                    p.displayClientMessage(Component.translatable("specialvats.reloading"), true);
                }
                else if (r.equals("NO_AMMO") || r.equals("NOT_GUN") || ++s.tries > 60) {
                    p.displayClientMessage(Component.translatable("specialvats.fail"), true);
                    exit(p);
                }
            }
            case 4 -> {
                face(p, le, part);
                if (++s.wait > 400) { Vats.msg(p, "specialvats.fail"); exit(p); return; }
                if (s.wait > 4 && !TaczHooks.reloading(p)) { s.state = 2; s.tries = 0; }
            }
            default -> { if (--s.wait <= 0) s.state = 0; }
        }
    }

    private static void face(ServerPlayer p, LivingEntity t, VatsPart part) {
        float[] a = angles(p, t, part);
        p.setXRot(a[0]); p.setYRot(a[1]); p.setYHeadRot(a[1]);
    }

    /** arrows fired by VATS: body-part damage and leg/arm effects */
    @SubscribeEvent
    public void arrowHurt(net.minecraftforge.event.entity.living.LivingHurtEvent e) {
        if (!(e.getSource().getDirectEntity() instanceof net.minecraft.world.entity.projectile.AbstractArrow a) || !(a.getOwner() instanceof ServerPlayer p)) return;
        var tag = a.getPersistentData();
        if (!tag.contains("vats_part") || tag.getInt("vats_tgt") != e.getEntity().getId()) return;
        SpecialData d = SpecialData.of(p);
        if (d == null) return;
        VatsPart part = VatsPart.of(tag.getInt("vats_part"));
        e.setAmount(e.getAmount() * d.vatsDmg(part));
        switch (part) {
            case LLEG, RLEG -> e.getEntity().addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 2));
            case LARM, RARM -> e.getEntity().addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 0));
            default -> { }
        }
    }

    @SubscribeEvent
    public void out(PlayerEvent.PlayerLoggedOutEvent e) {
        UUID id = e.getEntity().getUUID();
        if (e.getEntity() instanceof ServerPlayer sp) thaw(sp);
        ACTIVE.remove(id); SEQ.remove(id); SINCE.remove(id); SHOT.remove(id);
    }

    public static void msg(ServerPlayer p, String key) { p.displayClientMessage(Component.translatable(key), true); }
}

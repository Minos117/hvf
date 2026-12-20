package zaia.pokeball;

import net.minecraft.ChatFormatting;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.PathfinderMob;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.ai.goal.Goal;
import net.minecraft.world.entity.ai.goal.MeleeAttackGoal;
import net.minecraft.world.entity.ai.goal.target.TargetGoal;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.monster.RangedAttackMob;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.event.entity.living.LivingAttackEvent;
import net.minecraftforge.event.entity.living.LivingChangeTargetEvent;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.EnumSet;
import java.util.UUID;

/**
 * Mobs let out of a ball belong to the thrower: they follow, fight enemies, never hurt the owner or each other,
 * get stronger when fed, and live for a limited number of days. All of it lives in the mob's ForgeData.
 */
@Mod.EventBusSubscriber(modid = ZaiaPokeball.ID)
public final class Ally {
    public static final String OWNER = "zaiaOwner", MODE = "zaiaMode", LIFE = "zaiaLife", HP = "zaiaHp", DMG = "zaiaDmg", SPD = "zaiaSpd";
    public static final int DAY = 24000, START_LIFE = 5 * DAY, MAX_LIFE = 10 * DAY, MAX_UP = 20;
    private static final UUID HP_ID = UUID.fromString("6c0a3e2e-8f5a-4f0e-9a51-1a2b3c4d5e01"),
            DMG_ID = UUID.fromString("6c0a3e2e-8f5a-4f0e-9a51-1a2b3c4d5e02"),
            SPD_ID = UUID.fromString("6c0a3e2e-8f5a-4f0e-9a51-1a2b3c4d5e03");

    public static UUID owner(Entity e) { CompoundTag t = e.getPersistentData(); return t.hasUUID(OWNER) ? t.getUUID(OWNER) : null; }
    public static boolean isAlly(Entity e) { return e != null && owner(e) != null; }

    /** b is a's owner, or b is another ally of the same owner */
    public static boolean sameTeam(Entity a, Entity b) {
        if (a == null || b == null) return false;
        UUID o = owner(a);
        if (o == null) return b instanceof Player p && a instanceof Player q && p == q;
        if (b instanceof Player p) return p.getUUID().equals(o);
        return o.equals(owner(b));
    }

    // ---- NBT of a mob kept inside a ball ----
    public static CompoundTag forgeData(CompoundTag mob) { return mob.getCompound("ForgeData"); }
    public static void tagNbt(CompoundTag mob, UUID owner) { tagNbt(mob, owner, false); }
    public static void tagNbt(CompoundTag mob, UUID owner, boolean master) {
        CompoundTag fd = forgeData(mob);
        if (master) fd.putBoolean("zaiaMaster", true);
        if (owner != null) fd.putUUID(OWNER, owner);
        if (!fd.contains(LIFE)) fd.putInt(LIFE, START_LIFE);
        mob.put("ForgeData", fd);
        mob.putBoolean("PersistenceRequired", true);
    }
    public static int life(CompoundTag mob) { CompoundTag fd = forgeData(mob); return fd.contains(LIFE) ? fd.getInt(LIFE) : START_LIFE; }
    public static void setLife(CompoundTag mob, int v) { CompoundTag fd = forgeData(mob); fd.putInt(LIFE, v); mob.put("ForgeData", fd); }
    public static int level(CompoundTag fd) { return fd.getInt(HP) + fd.getInt(DMG) + fd.getInt(SPD); }

    // ---- live mob ----
    static void setup(Mob m) {
        m.setPersistenceRequired();
        m.targetSelector.removeAllGoals(g -> true);
        m.targetSelector.addGoal(1, new AllyTarget(m));
        m.goalSelector.addGoal(1, new Guns.Shoot(m));
        m.goalSelector.addGoal(1, new Weapons.Archer(m));
        if (m instanceof PathfinderMob pm) m.goalSelector.addGoal(2, new Weapons.Melee(pm));
        m.setCanPickUpLoot(false);
        if (m instanceof PathfinderMob pm) {
            m.goalSelector.addGoal(6, new Follow(pm));
            boolean melee = m.goalSelector.getAvailableGoals().stream().anyMatch(w -> w.getGoal() instanceof MeleeAttackGoal);
            if (!melee && !(m instanceof RangedAttackMob) && m.getAttribute(Attributes.ATTACK_DAMAGE) != null)
                m.goalSelector.addGoal(3, new MeleeAttackGoal(pm, 1.2, true));
        }
        m.setTarget(null);
        applyStats(m);
    }

    static void applyStats(Mob m) {
        CompoundTag t = m.getPersistentData();
        mod(m, Attributes.MAX_HEALTH, HP_ID, t.getInt(HP) * 4.0, AttributeModifier.Operation.ADDITION);
        mod(m, Attributes.ATTACK_DAMAGE, DMG_ID, t.getInt(DMG) * 2.0, AttributeModifier.Operation.ADDITION);
        mod(m, Attributes.MOVEMENT_SPEED, SPD_ID, t.getInt(SPD) * 0.05, AttributeModifier.Operation.MULTIPLY_BASE);
    }

    private static void mod(Mob m, Attribute a, UUID id, double v, AttributeModifier.Operation op) {
        AttributeInstance in = m.getAttribute(a);
        if (in == null) return;
        in.removeModifier(id);
        if (v != 0) in.addPermanentModifier(new AttributeModifier(id, "zaia ally", v, op));
    }

    static Player ownerPlayer(Mob m) { UUID o = owner(m); return o == null ? null : m.level().getPlayerByUUID(o); }
    static boolean staying(Mob m) { return m.getPersistentData().getInt(MODE) == 1; }

    // ---- events ----
    @SubscribeEvent
    public static void drops(net.minecraftforge.event.entity.living.LivingDropsEvent e) {
        if (!(e.getEntity() instanceof Mob m) || !isAlly(m)) return;
        var bag = Guns.bag(m);
        for (int i = 0; i < bag.getContainerSize(); i++) {
            ItemStack s = bag.getItem(i);
            if (!s.isEmpty()) e.getDrops().add(new net.minecraft.world.entity.item.ItemEntity(m.level(), m.getX(), m.getY(), m.getZ(), s.copy()));
        }
        bag.clearContent();
    }

    @SubscribeEvent
    public static void join(EntityJoinLevelEvent e) {
        if (!e.getLevel().isClientSide && e.getEntity() instanceof Mob m && isAlly(m)) setup(m);
    }

    @SubscribeEvent
    public static void attack(LivingAttackEvent e) {
        Entity a = e.getSource().getEntity();
        LivingEntity v = e.getEntity();
        if (a == null || a == v) return;
        if (isAlly(a) && sameTeam(a, v)) { e.setCanceled(true); return; }
        if (a instanceof Player p && isAlly(v) && sameTeam(v, p) && !p.isShiftKeyDown()) e.setCanceled(true);
    }

    /** second line of defence: some mobs and mods skip the attack event, so the hurt and damage events are checked too */
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void hurt(net.minecraftforge.event.entity.living.LivingHurtEvent e) {
        Entity a = e.getSource().getEntity();
        if (a != null && a != e.getEntity() && isAlly(a) && sameTeam(a, e.getEntity())) e.setCanceled(true);
    }
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void damage(net.minecraftforge.event.entity.living.LivingDamageEvent e) {
        Entity a = e.getSource().getEntity();
        if (a != null && a != e.getEntity() && isAlly(a) && sameTeam(a, e.getEntity())) e.setCanceled(true);
    }

    /** forget the owner as a target, also for brain-driven mobs (piglins, hoglins, wardens...) and angry neutral mobs */
    static void calm(Mob m) {
        LivingEntity t = m.getTarget();
        if (t != null && sameTeam(m, t)) m.setTarget(null);
        try {
            var b = m.getBrain();
            b.getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_TARGET).ifPresent(x -> { if (sameTeam(m, x)) b.eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.ATTACK_TARGET); });
            b.getMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.ANGRY_AT).ifPresent(id -> { UUID o = owner(m); if (id.equals(o)) b.eraseMemory(net.minecraft.world.entity.ai.memory.MemoryModuleType.ANGRY_AT); });
        } catch (Throwable ignored) { }
        if (m instanceof net.minecraft.world.entity.NeutralMob nm && nm.getPersistentAngerTarget() != null && nm.getPersistentAngerTarget().equals(owner(m))) nm.stopBeingAngry();
    }

    @SubscribeEvent
    public static void target(LivingChangeTargetEvent e) {
        if (isAlly(e.getEntity()) && e.getNewTarget() != null && sameTeam(e.getEntity(), e.getNewTarget())) e.setCanceled(true);
    }

    @SubscribeEvent
    public static void tick(LivingEvent.LivingTickEvent e) {
        if (!(e.getEntity() instanceof Mob m) || m.level().isClientSide || !isAlly(m)) return;
        calm(m);
        if (m.tickCount % 20 != 0) return;
        CompoundTag t = m.getPersistentData();
        int life = (t.contains(LIFE) ? t.getInt(LIFE) : START_LIFE) - 20;
        t.putInt(LIFE, life);
        Player o = ownerPlayer(m);
        if (life <= 0) {
            if (o != null) o.sendSystemMessage(Component.translatable("msg.zaiapokeball.old_age", m.getName()).withStyle(ChatFormatting.GRAY));
            m.kill();
            return;
        }
        if (!(m instanceof PathfinderMob) && o != null && !staying(m) && m.distanceToSqr(o) > 48 * 48)
            m.teleportTo(o.getX(), o.getY() + 3, o.getZ());
    }

    @SubscribeEvent
    public static void interact(PlayerInteractEvent.EntityInteract e) {
        if (!(e.getTarget() instanceof Mob m) || e.getLevel().isClientSide) return;
        Player p = e.getEntity();
        if (!isAlly(m) || !sameTeam(m, p)) return;
        ItemStack s = e.getItemStack();
        if (s.isEmpty()) {
            if (p.isShiftKeyDown()) { toggle(m); stats(p, m); }
            else if (p instanceof net.minecraft.server.level.ServerPlayer sp) AllyMenu.open(sp, m);
        } else { int r = feed(p, m, s); if (r == 0) return; if (r == 1) stats(p, m); }
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
    }

    static void toggle(Mob m) { setMode(m, staying(m) ? 0 : 1); }
    static void setMode(Mob m, int mode) { m.getPersistentData().putInt(MODE, mode); m.getNavigation().stop(); }

    /** uses one item on the ally. returns 0 = not a feed item, 1 = used, 2 = known item but nothing to raise */
    static int feed(Player p, Mob m, ItemStack s) {
        CompoundTag t = m.getPersistentData();
        String up = null;
        if (s.is(Items.DIAMOND) && m.getAttribute(Attributes.ATTACK_DAMAGE) != null) up = DMG;
        else if (s.is(Items.GOLD_INGOT)) up = HP;
        else if (s.is(Items.SUGAR)) up = SPD;
        if (up != null) {
            if (t.getInt(up) >= MAX_UP) { p.displayClientMessage(Component.translatable("msg.zaiapokeball.maxed"), true); return 2; }
            t.putInt(up, t.getInt(up) + 1);
            applyStats(m);
            if (up.equals(HP)) m.heal(4);
        } else if (s.isEdible()) {
            int life = t.contains(LIFE) ? t.getInt(LIFE) : START_LIFE;
            if (life >= MAX_LIFE - 100) { p.displayClientMessage(Component.translatable("msg.zaiapokeball.full"), true); return 2; }
            t.putInt(LIFE, Math.min(MAX_LIFE, life + DAY));
            m.heal(4);
        } else return 0;
        if (!p.getAbilities().instabuild) s.shrink(1);
        if (m.level() instanceof ServerLevel sl) sl.sendParticles(net.minecraft.core.particles.ParticleTypes.HAPPY_VILLAGER, m.getX(), m.getY() + m.getBbHeight(), m.getZ(), 8, 0.3, 0.3, 0.3, 0);
        return 1;
    }

    /** packs a live ally back into a full ball */
    static ItemStack ballOf(Mob m) {
        CompoundTag tag = new CompoundTag();
        m.save(tag);
        tag.remove("UUID"); tag.remove("Passengers"); tag.remove("Motion"); tag.remove("Pos");
        boolean master = m.getPersistentData().getBoolean("zaiaMaster");
        ItemStack full = new ItemStack(master ? ZaiaPokeball.MASTER_FULL.get() : ZaiaPokeball.FULL.get());
        CompoundTag it = full.getOrCreateTag();
        it.put("Mob", tag);
        it.putString("MobName", m.getName().getString());
        it.putFloat("Hp", m.getHealth());
        it.putFloat("MaxHp", m.getMaxHealth());
        return full;
    }

    static void stats(Player p, Mob m) {
        CompoundTag t = m.getPersistentData();
        var dmg = m.getAttribute(Attributes.ATTACK_DAMAGE);
        p.displayClientMessage(Component.translatable("msg.zaiapokeball.stats", m.getName(), level(t),
                (int) m.getHealth(), (int) m.getMaxHealth(), dmg == null ? "-" : String.format("%.0f", dmg.getValue()),
                String.format("%.1f", (t.contains(LIFE) ? t.getInt(LIFE) : START_LIFE) / (double) DAY),
                Component.translatable(staying(m) ? "msg.zaiapokeball.stay" : "msg.zaiapokeball.follow")), true);
    }

    /** owner's enemies first, then whatever hit us, then the nearest monster */
    static class AllyTarget extends TargetGoal {
        private LivingEntity pick;
        AllyTarget(Mob m) { super(m, false); setFlags(EnumSet.of(Goal.Flag.TARGET)); }

        private boolean ok(LivingEntity t) { return t != null && t.isAlive() && t != mob && !sameTeam(mob, t) && !(t instanceof Player pl && pl.isCreative()); }

        private int wait;
        // goal checks run only every other tick (odd or even depending on the mob id), so count calls instead of using tickCount
        @Override public boolean canUse() {
            if (++wait < 5) return false;
            wait = 0;
            Player o = ownerPlayer(mob);
            pick = null;
            if (o != null) {
                if (ok(o.getLastHurtByMob())) pick = o.getLastHurtByMob();
                else if (ok(o.getLastHurtMob()) && o.tickCount - o.getLastHurtMobTimestamp() < 200) pick = o.getLastHurtMob();
            }
            if (pick == null && ok(mob.getLastHurtByMob())) pick = mob.getLastHurtByMob();
            if (pick == null) {
                double r = staying(mob) ? 8 : 16;
                pick = mob.level().getEntitiesOfClass(LivingEntity.class, mob.getBoundingBox().inflate(r, 6, r),
                                x -> x instanceof Enemy && ok(x))
                        .stream().min((a, b) -> Double.compare(a.distanceToSqr(mob), b.distanceToSqr(mob))).orElse(null);
            }
            return pick != null;
        }
        @Override public void start() { mob.setTarget(pick); super.start(); }
    }

    /** walk after the owner; teleport when far away */
    static class Follow extends Goal {
        private final PathfinderMob m;
        private Player o;
        Follow(PathfinderMob m) { this.m = m; setFlags(EnumSet.of(Goal.Flag.MOVE)); }

        @Override public boolean canUse() {
            if (staying(m)) return false;
            o = ownerPlayer(m);
            if (o == null || o.isSpectator()) return false;
            double d = m.distanceToSqr(o);
            LivingEntity t = m.getTarget();
            if (t != null && t.isAlive()) return d > 24 * 24;
            return d > 49;
        }
        @Override public boolean canContinueToUse() {
            if (o == null || staying(m) || m.getNavigation().isDone()) return false;
            LivingEntity t = m.getTarget();
            return (t == null || !t.isAlive()) && m.distanceToSqr(o) > 9;
        }
        @Override public void start() { m.getNavigation().moveTo(o, 1.2); }
        @Override public void tick() {
            if (o == null) return;
            if (m.distanceToSqr(o) > 24 * 24) {
                m.getNavigation().stop();
                m.teleportTo(o.getX() + m.getRandom().nextInt(3) - 1, o.getY(), o.getZ() + m.getRandom().nextInt(3) - 1);
            } else if ((m.tickCount + m.getId()) % 10 < 2) m.getNavigation().moveTo(o, 1.2);
        }
        @Override public void stop() { m.getNavigation().stop(); }
    }

    private Ally() { }
}

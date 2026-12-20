package zaia.gadgets;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.Comparator;
import java.util.List;
import java.util.UUID;

/** flying gun drone. Takes the gun's damage and fire rate from TACZ, fires its own bullets, runs on a battery. */
public class DroneEntity extends Entity {
    private final ItemStack[] inv = new ItemStack[DroneBE.SIZE];
    private UUID owner;
    private int mode, cooldown, retarget;
    private boolean returning;
    private LivingEntity target;

    public DroneEntity(EntityType<? extends DroneEntity> t, Level l) {
        super(t, l);
        noPhysics = true;
        for (int i = 0; i < inv.length; i++) inv[i] = ItemStack.EMPTY;
    }

    /** turn the landed drone block at pos into a flying drone */
    static void deploy(ServerLevel l, BlockPos pos, DroneBE be, Player owner) {
        DroneEntity d = new DroneEntity(Reg.DRONE.get(), l);
        for (int i = 0; i < DroneBE.SIZE; i++) d.inv[i] = be.getItem(i).copy();
        d.owner = owner.getUUID();
        d.mode = be.mode;
        d.syncGun();
        d.setPos(pos.getX() + .5, pos.getY() + .6, pos.getZ() + .5);
        be.clearContent();
        l.removeBlock(pos, false);
        l.addFreshEntity(d);
    }

    private double tx, ty, tz;
    private float tyaw;
    private int tsteps;

    @Override
    public void lerpTo(double x, double y, double z, float yRot, float xRot, int steps, boolean teleport) {
        tx = x; ty = y; tz = z; tyaw = yRot; tsteps = Math.max(1, steps);
    }

    private static final net.minecraft.network.syncher.EntityDataAccessor<ItemStack> GUN =
            net.minecraft.network.syncher.SynchedEntityData.defineId(DroneEntity.class, net.minecraft.network.syncher.EntityDataSerializers.ITEM_STACK);
    private static final byte SHOT = 61;
    @Override protected void defineSynchedData() { entityData.define(GUN, ItemStack.EMPTY); }
    private void syncGun() { entityData.set(GUN, inv[0].copy()); }

    /** client: the gun's own TACZ shot sound, or the laser when TACZ can't play it */
    @Override
    public void handleEntityEvent(byte id) {
        if (id != SHOT) { super.handleEntityEvent(id); return; }
        if (!TaczLink.loaded() || !TaczSound.shot(this, entityData.get(GUN)))
            level().playLocalSound(getX(), getY(), getZ(), Reg.LASER.get(), SoundSource.NEUTRAL, 1.2f, 0.9f + random.nextFloat() * 0.2f, false);
    }

    @Override
    protected void readAdditionalSaveData(CompoundTag t) {
        for (int i = 0; i < inv.length; i++) inv[i] = ItemStack.of(t.getCompound("I" + i));
        if (t.hasUUID("Owner")) owner = t.getUUID("Owner");
        mode = t.getInt("Mode");
        returning = t.getBoolean("Ret");
        syncGun();
    }

    @Override
    protected void addAdditionalSaveData(CompoundTag t) {
        for (int i = 0; i < inv.length; i++) t.put("I" + i, inv[i].save(new CompoundTag()));
        if (owner != null) t.putUUID("Owner", owner);
        t.putInt("Mode", mode);
        t.putBoolean("Ret", returning);
    }

    @Override public boolean isPickable() { return true; }
    @Override public boolean isPushable() { return false; }
    @Override
    public boolean hurt(DamageSource s, float a) {
        if (!level().isClientSide && s.getEntity() != null && s.getEntity().getUUID().equals(owner)) returning = true; // hit it to call it home
        return false;
    }

    @Override
    public InteractionResult interact(Player p, InteractionHand h) {
        if (level().isClientSide) return InteractionResult.SUCCESS;
        if (p.getUUID().equals(owner)) { returning = true; p.displayClientMessage(Component.translatable("msg.zaiagadgets.drone_recall"), true); }
        return InteractionResult.CONSUME;
    }

    private ItemStack battery() { return inv[1]; }

    @Override
    public void tick() {
        super.tick();
        if (level().isClientSide) {
            if (tsteps > 0) {
                setPos(getX() + (tx - getX()) / tsteps, getY() + (ty - getY()) / tsteps, getZ() + (tz - getZ()) / tsteps);
                setYRot(getYRot() + net.minecraft.util.Mth.wrapDegrees(tyaw - getYRot()) / tsteps);
                tsteps--;
            }
            return;
        }
        ServerLevel sl = (ServerLevel) level();
        Entity o = owner == null ? null : sl.getEntity(owner);
        Player op = o instanceof Player pp ? pp : null;
        // power
        Charge.extract(battery(), GConfig.IDLE_DRAIN.get(), false);
        if (Charge.get(battery()) <= 0 || !TaczLink.isGun(inv[0])) returning = true;
        if (cooldown > 0) cooldown--;
        // far away from the owner: catch up
        if (op != null && (op.level() != level() || distanceToSqr(op) > 96 * 96)) {
            if (op.level() == level()) setPos(op.getX(), op.getY() + 2, op.getZ());
            else returning = true;
        }
        if (returning) {
            target = null;
            if (op == null || op.level() != level()) { land(sl, op); return; }
            Vec3 goal = op.position().add(0, 1.2, 0);
            flyTo(goal, 0.5);
            if (position().distanceToSqr(goal) < 4) land(sl, op);
            return;
        }
        if (--retarget <= 0) { retarget = 8; target = pickTarget(sl, op); }
        Vec3 goal;
        if (op != null) {
            float yaw = (float) Math.toRadians(op.getYRot());
            double bob = Math.sin(tickCount * 0.12) * 0.15;
            double fx = -Math.sin(yaw), fz = Math.cos(yaw), rx = -Math.cos(yaw), rz = -Math.sin(yaw);
            goal = op.position().add(-fx * 1.0 + rx * 1.3, 3.8 + bob, -fz * 1.0 + rz * 1.3);
        } else goal = position();
        flyTo(goal, 0.35);
        if (target != null && target.isAlive()) {
            Vec3 d = target.getEyePosition().subtract(position());
            turn((float) Math.toDegrees(Math.atan2(-d.x, d.z)));
            shoot(sl, op);
        } else if (op != null) turn(op.getYRot());
    }

    private void turn(float want) {
        float d = net.minecraft.util.Mth.wrapDegrees(want - getYRot());
        setYRot(getYRot() + net.minecraft.util.Mth.clamp(d, -6f, 6f));
    }

    private void flyTo(Vec3 goal, double max) {
        Vec3 d = goal.subtract(position());
        double len = d.length();
        if (len < 0.05) return;
        Vec3 step = d.scale(0.15);
        if (step.length() > max) step = step.normalize().scale(max);
        setPos(getX() + step.x, getY() + step.y, getZ() + step.z);
    }

    private LivingEntity pickTarget(ServerLevel sl, Player op) {
        double r = GConfig.RANGE.get();
        List<LivingEntity> l = sl.getEntitiesOfClass(LivingEntity.class, getBoundingBox().inflate(r), e -> e.isAlive() && wanted(e, op) && los(e));
        return l.stream().min(Comparator.comparingDouble(this::distanceToSqr)).orElse(null);
    }

    private boolean wanted(LivingEntity e, Player op) {
        if (e instanceof Player || e == op) return false;
        if (e instanceof TamableAnimal t && t.isTame()) return false;
        if (e.getPersistentData().hasUUID("zaiaOwner")) return false; // Poke Ball allies
        boolean atk = op != null && (e instanceof Mob m && m.getTarget() == op || op.getLastHurtByMob() == e);
        if (atk || e instanceof Enemy) return true;
        return mode == 1 && e instanceof Animal;
    }

    private boolean los(Entity e) {
        return level().clip(new ClipContext(position(), e.getEyePosition(), ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, this)).getType() == HitResult.Type.MISS;
    }

    private void shoot(ServerLevel sl, Player op) {
        if (cooldown > 0) return;
        int cost = GConfig.SHOT_COST.get();
        if (Charge.get(battery()) < cost) { returning = true; return; }
        boolean fired = false;
        for (int i = 2; i < 5 && !fired; i++) {
            ItemStack st = inv[i];
            if (st.isEmpty()) continue;
            if (TaczLink.isBox(st)) fired = TaczLink.boxShot(st);
            else { fired = true; if (tickCount % GConfig.AMMO_PER_ITEM.get() == 0) st.shrink(1); }
        }
        if (!fired) { returning = true; return; }
        Charge.extract(battery(), cost, false);
        cooldown = Math.max(1, Math.round(1200f / Math.max(1, TaczLink.rpm(inv[0]))));
        Vec3 from = position().add(0, -0.1, 0), to = target.getEyePosition();
        Vec3 dir = to.subtract(from);
        // red laser beam from both wing guns
        var red = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(1f, 0.1f, 0.08f), 0.9f);
        Vec3 side = new Vec3(-dir.z, 0, dir.x).normalize().scale(0.9);
        for (Vec3 g : new Vec3[]{from.add(side), from.subtract(side)}) {
            Vec3 d = to.subtract(g);
            int n = Math.max(6, (int) (d.length() * 3));
            for (int i = 1; i <= n; i++) { Vec3 q = g.add(d.scale(i / (double) n)); sl.sendParticles(red, q.x, q.y, q.z, 1, 0, 0, 0, 0); }
        }
        sl.broadcastEntityEvent(this, SHOT);
        DamageSource src = op != null ? sl.damageSources().playerAttack(op) : sl.damageSources().generic();
        Shot.fire(sl, this, null, inv[0], TaczLink.spec(inv[0]), from, target, src, sl.damageSources().explosion(this, op), e -> friend(e, op));
    }

    /** never hit by the drone's pellets or blasts: players, the owner's pets and Poke Ball allies */
    boolean friend(Entity e, Player op) {
        if (e == this || e instanceof Player) return true;
        if (e instanceof TamableAnimal t && t.isTame()) return true;
        return e.getPersistentData().hasUUID("zaiaOwner");
    }

    /** TACZ creative ammo boxes never run out */
    private static boolean infinite(ItemStack s) {
        var k = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(s.getItem());
        return k != null && k.getPath().contains("creative") && k.getPath().contains("ammo");
    }

    private void land(ServerLevel sl, Player op) {
        BlockPos p = blockPosition();
        BlockPos spot = null;
        search:
        for (int dy = 0; dy >= -10; dy--) {
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                BlockPos c = p.offset(dx, dy, dz);
                BlockState here = sl.getBlockState(c), below = sl.getBlockState(c.below());
                if (here.canBeReplaced() && here.getFluidState().isEmpty() && below.isFaceSturdy(sl, c.below(), Direction.UP)) { spot = c; break search; }
            }
        }
        if (spot != null) {
            sl.setBlock(spot, Reg.DRONE_BLOCK.get().defaultBlockState().setValue(DroneBlock.FACING, Direction.fromYRot(getYRot()).getAxis().isHorizontal() ? Direction.fromYRot(getYRot()) : Direction.NORTH), 3);
            if (sl.getBlockEntity(spot) instanceof DroneBE be) { for (int i = 0; i < inv.length; i++) be.setItem(i, inv[i]); be.mode = mode; }
        } else for (ItemStack s : inv) if (!s.isEmpty()) sl.addFreshEntity(new ItemEntity(sl, getX(), getY(), getZ(), s));
        discard();
    }
}

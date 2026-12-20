package zaia.gadgets;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.Item;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

/** a thrown Fusion Core: sticks where it lands, beeps faster and faster, then a mini-nuke blast that breaks blocks */
public class FusionBomb extends ThrowableItemProjectile {
    private int fuse = -1;
    private boolean stuck;

    public FusionBomb(EntityType<? extends FusionBomb> t, Level l) { super(t, l); }
    public FusionBomb(Level l, LivingEntity owner) { super(Reg.FUSION_BOMB.get(), owner, l); }

    @Override protected Item getDefaultItem() { return Reg.CORE.get(); }

    @Override
    protected void onHit(HitResult r) {
        if (stuck) return;
        stuck = true;
        Vec3 p = r.getLocation();
        setPos(p.x, p.y + 0.05, p.z);
        setDeltaMovement(Vec3.ZERO);
        setNoGravity(true);
        level().playSound(null, getX(), getY(), getZ(), SoundEvents.METAL_HIT, SoundSource.BLOCKS, 1f, 0.7f);
    }

    @Override
    public void tick() {
        if (stuck) { setDeltaMovement(Vec3.ZERO); baseTick(); } else super.tick();
        if (level().isClientSide) return;
        if (fuse < 0) fuse = GConfig.BOMB_FUSE.get();
        fuse--;
        ServerLevel sl = (ServerLevel) level();
        int every = fuse > 100 ? 20 : fuse > 40 ? 10 : 4;
        if (fuse % every == 0) {
            sl.playSound(null, getX(), getY(), getZ(), SoundEvents.NOTE_BLOCK_PLING.value(), SoundSource.BLOCKS, 2f, fuse > 100 ? 1.2f : fuse > 40 ? 1.6f : 2f);
            sl.sendParticles(new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(0.3f, 1f, 0.45f), 1.5f), getX(), getY() + 0.3, getZ(), 6, 0.15, 0.15, 0.15, 0);
        }
        if (fuse <= 0) boom(sl);
    }

    private void boom(ServerLevel sl) {
        discard();
        float power = GConfig.BOMB_POWER.get();
        sl.explode(this, getX(), getY(), getZ(), power, true, Level.ExplosionInteraction.TNT);
        // mushroom cloud
        for (int i = 0; i < 12; i++) sl.sendParticles(ParticleTypes.EXPLOSION_EMITTER, getX(), getY() + i * power / 6.0, getZ(), 1, power / 8.0, 0.5, power / 8.0, 0);
        sl.sendParticles(ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, getX(), getY() + power * 2, getZ(), 300, power / 2.0, power / 4.0, power / 2.0, 0.02);
        sl.sendParticles(ParticleTypes.FLASH, getX(), getY() + 1, getZ(), 5, 1, 1, 1, 0);
        sl.playSound(null, getX(), getY(), getZ(), SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 16f, 0.5f);
    }

    @Override public boolean isPickable() { return false; }

    @Override
    public void addAdditionalSaveData(CompoundTag t) { super.addAdditionalSaveData(t); t.putInt("Fuse", fuse); t.putBoolean("Stuck", stuck); }
    @Override
    public void readAdditionalSaveData(CompoundTag t) { super.readAdditionalSaveData(t); fuse = t.getInt("Fuse"); stuck = t.getBoolean("Stuck"); if (stuck) setNoGravity(true); }
}

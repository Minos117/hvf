package zaia.pokeball;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;
import net.minecraftforge.network.NetworkHooks;

public class PokeballEntity extends ThrowableItemProjectile {
    public PokeballEntity(EntityType<? extends PokeballEntity> t, Level l) { super(t, l); }
    public PokeballEntity(Level l, LivingEntity owner) { super(ZaiaPokeball.THROWN.get(), owner, l); }

    @Override protected Item getDefaultItem() { return ZaiaPokeball.BALL.get(); }
    @Override public Packet<ClientGamePacketListener> getAddEntityPacket() { return NetworkHooks.getEntitySpawningPacket(this); }

    private boolean isFull() { return getItem().is(ZaiaPokeball.FULL.get()) || getItem().is(ZaiaPokeball.MASTER_FULL.get()); }
    private boolean isMaster() { return getItem().is(ZaiaPokeball.MASTER.get()) || getItem().is(ZaiaPokeball.MASTER_FULL.get()); }
    private ItemStack empty() { return new ItemStack(isMaster() ? ZaiaPokeball.MASTER.get() : ZaiaPokeball.BALL.get()); }

    /** mobs whose right click is their own action (trading, riding) stay uncatchable */
    public static boolean interactive(Entity t) {
        return t instanceof net.minecraft.world.item.trading.Merchant || t instanceof net.minecraft.world.entity.Saddleable
                || t instanceof net.minecraft.world.entity.PlayerRideable || t instanceof net.minecraft.world.entity.animal.horse.AbstractHorse;
    }

    @Override protected void onHitEntity(EntityHitResult r) {
        if (level().isClientSide) return;
        Entity t = r.getEntity();
        if (isFull()) { release(t.position()); return; }
        if (t instanceof net.minecraft.world.entity.boss.EnderDragonPart part) t = part.parentMob;
        boolean boss = t.getType().is(Tags.EntityTypes.BOSSES) || t instanceof net.minecraft.world.entity.boss.enderdragon.EnderDragon || t instanceof net.minecraft.world.entity.boss.wither.WitherBoss;
        if (interactive(t)) {
            if (getOwner() instanceof Player p) p.displayClientMessage(Component.translatable("msg.zaiapokeball.cant_interact"), true);
            giveBack(position());
            return;
        }
        if (!(t instanceof LivingEntity le) || t instanceof Player || !le.isAlive() || (boss && !isMaster())) {
            if (getOwner() instanceof Player p) p.displayClientMessage(Component.translatable("msg.zaiapokeball.cant"), true);
            giveBack(position());
            return;
        }
        Player owner = getOwner() instanceof Player p ? p : null;
        double chance = isMaster() || (owner != null && (owner.getAbilities().instabuild || Ally.sameTeam(le, owner))) ? 1.0 : Math.min(0.95, 0.2 + 0.75 * (1.0 - le.getHealth() / Math.max(1f, le.getMaxHealth())));
        String name = le.getName().getString();
        CompoundTag tag = new CompoundTag();
        if (random.nextDouble() < chance && le.save(tag)) {
            tag.remove("UUID"); tag.remove("Passengers"); tag.remove("Motion"); tag.remove("Pos");
            ItemStack full = new ItemStack(isMaster() ? ZaiaPokeball.MASTER_FULL.get() : ZaiaPokeball.FULL.get());
            CompoundTag it = full.getOrCreateTag();
            it.put("Mob", tag);
            it.putString("MobName", name);
            it.putFloat("Hp", le.getHealth());
            it.putFloat("MaxHp", le.getMaxHealth());
            Vec3 at = le.position();
            le.discard();
            ((ServerLevel) level()).sendParticles(ParticleTypes.POOF, at.x, at.y + le.getBbHeight() / 2, at.z, 14, 0.3, 0.3, 0.3, 0.02);
            level().playSound(null, at.x, at.y, at.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7f, 1.6f);
            if (owner != null) {
                owner.displayClientMessage(Component.translatable("msg.zaiapokeball.caught", name), true);
                net.minecraftforge.items.ItemHandlerHelper.giveItemToPlayer(owner, full);
            } else level().addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(level(), at.x, at.y, at.z, full));
        } else {
            if (owner != null) owner.displayClientMessage(Component.translatable("msg.zaiapokeball.escaped", name), true);
            level().playSound(null, getX(), getY(), getZ(), SoundEvents.ITEM_BREAK, SoundSource.PLAYERS, 0.7f, 1.0f);
            giveBack(position());
            return;
        }
        discard();
    }

    @Override protected void onHitBlock(BlockHitResult r) {
        if (level().isClientSide) return;
        Vec3 at = r.getLocation().add(r.getDirection().getStepX() * 0.5, r.getDirection().getStepY() * 0.5, r.getDirection().getStepZ() * 0.5);
        if (isFull()) release(at); else giveBack(position());
    }

    /** the mob inside a full ball comes out at 'at'; the ball falls as an empty one */
    private void release(Vec3 at) {
        CompoundTag t = getItem().getTag();
        if (t != null && t.contains("Mob")) {
            CompoundTag mob = t.getCompound("Mob").copy();
            Ally.tagNbt(mob, getOwner() instanceof Player p ? p.getUUID() : null, isMaster());
            Entity e = EntityType.loadEntityRecursive(mob, level(), x -> { x.moveTo(at.x, at.y, at.z, random.nextFloat() * 360f, 0f); return x; });
            if (e != null) {
                level().addFreshEntity(e);
                ((ServerLevel) level()).sendParticles(ParticleTypes.POOF, at.x, at.y + 0.5, at.z, 14, 0.3, 0.3, 0.3, 0.02);
                level().playSound(null, at.x, at.y, at.z, SoundEvents.ENDERMAN_TELEPORT, SoundSource.PLAYERS, 0.7f, 1.2f);
            }
        }
        drop(empty(), at);
        discard();
    }

    private void giveBack(Vec3 at) { drop(empty(), at); discard(); }

    private void drop(ItemStack s, Vec3 at) { level().addFreshEntity(new net.minecraft.world.entity.item.ItemEntity(level(), at.x, at.y + 0.2, at.z, s)); }
}

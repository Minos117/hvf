package zaia.gadgets;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

public class SummonedSword extends AbstractArrow {
    /** the fired sword flies at most this many blocks */
    public static final double RANGE = 20.0;
    private double sx, sy, sz;
    private boolean started;

    public SummonedSword(EntityType<? extends SummonedSword> t, Level l) { super(t, l); }

    public SummonedSword(Level l, LivingEntity owner) {
        super(Reg.SWORD.get(), owner, l);
        setNoGravity(true);
        pickup = Pickup.DISALLOWED;
    }

    @Override protected ItemStack getPickupItem() { return ItemStack.EMPTY; }

    @Override
    public void tick() {
        if (!started) { started = true; sx = getX(); sy = getY(); sz = getZ(); }
        super.tick();
        if (!level().isClientSide() && (tickCount > 600 || distanceToSqr(sx, sy, sz) > RANGE * RANGE)) discard();
    }

    @Override
    protected void onHitEntity(EntityHitResult r) {
        super.onHitEntity(r);
        if (!level().isClientSide()) discard();
    }

    @Override
    protected void onHitBlock(BlockHitResult r) {
        super.onHitBlock(r);
        if (!level().isClientSide()) discard();
    }
}

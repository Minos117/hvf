package zaia.aim;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.projectile.AbstractArrow;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.EntityHitResult;

public class SummonedSword extends AbstractArrow {
    public SummonedSword(EntityType<? extends SummonedSword> t, Level l) { super(t, l); }

    public SummonedSword(Level l, LivingEntity owner) {
        super(Reg.SWORD.get(), owner, l);
        setNoGravity(true);
        pickup = Pickup.DISALLOWED;
    }

    @Override protected ItemStack getPickupItem() { return ItemStack.EMPTY; }

    @Override
    public void tick() {
        super.tick();
        if (!level().isClientSide() && tickCount > 600) discard();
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

package zaia.season;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;

/** right-click a puddle or flood water: wipes the rain water (not lakes, rivers or water you placed) in a 5x5 patch */
public class Squeegee extends Item {
    public Squeegee() { super(new Item.Properties().durability(200)); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) {
        ItemStack s = p.getItemInHand(h);
        BlockHitResult hit = getPlayerPOVHitResult(l, p, ClipContext.Fluid.ANY);
        if (hit.getType() != HitResult.Type.BLOCK) return InteractionResultHolder.pass(s);
        if (!p.mayBuild()) return InteractionResultHolder.pass(s);
        if (l.isClientSide) return InteractionResultHolder.success(s);
        ServerLevel sl = (ServerLevel) l;
        Puddles.Data d = Puddles.Data.get(sl);
        BlockPos c = hit.getBlockPos();
        int n = 0;
        for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int dy = -1; dy <= 1; dy++) {
            BlockPos q = c.offset(dx, dy, dz);
            if (!sl.mayInteract(p, q)) continue;
            var st = sl.getBlockState(q);
            if (!st.is(Blocks.WATER)) continue;
            boolean src = st.getFluidState().isSource();
            if (ZaiaSeason.HYDRA) { if (st.getFluidState().getAmount() > 2) continue; } // Hydraulica: only thin puddles, never real water bodies
            else if (src && !d.drop(q)) continue; // only rain water: natural and placed sources stay
            sl.setBlock(q, Blocks.AIR.defaultBlockState(), 3);
            n++;
        }
        if (n == 0) return InteractionResultHolder.pass(s);
        sl.sendParticles(ParticleTypes.SPLASH, c.getX() + 0.5, c.getY() + 1.0, c.getZ() + 0.5, 12, 0.8, 0.1, 0.8, 0.05);
        sl.playSound(null, c, SoundEvents.BUCKET_FILL, SoundSource.PLAYERS, 0.5f, 1.4f);
        s.hurtAndBreak(1, p, x -> x.broadcastBreakEvent(h));
        p.getCooldowns().addCooldown(this, 8);
        return InteractionResultHolder.success(s);
    }
}

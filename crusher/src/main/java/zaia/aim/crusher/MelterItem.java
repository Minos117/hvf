package zaia.aim.crusher;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;

/** places the controller at the aimed spot (bottom centre) and fills the 3x3x5 volume with part blocks */
public class MelterItem extends BlockItem {
    public MelterItem(Block b, Properties p) { super(b, p); }

    @Override
    public InteractionResult useOn(UseOnContext c) {
        Level l = c.getLevel();
        BlockPos base = new BlockPlaceContext(c).getClickedPos();
        Player pl = c.getPlayer();
        if (base.getY() + MelterBlock.H > l.getMaxBuildHeight() || base.getY() < l.getMinBuildHeight()) return fail(pl, l);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int dy = 0; dy < MelterBlock.H; dy++)
            if (!l.getBlockState(base.offset(dx, dy, dz)).canBeReplaced()) return fail(pl, l);
        if (l.isClientSide) return InteractionResult.SUCCESS;
        l.setBlock(base, ZaiaCrusher.MELTER.get().defaultBlockState(), 3);
        for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int dy = 0; dy < MelterBlock.H; dy++) {
            BlockPos q = base.offset(dx, dy, dz);
            if (q.equals(base)) continue;
            l.setBlock(q, ZaiaCrusher.MELTER_PART.get().defaultBlockState(), 3);
            if (l.getBlockEntity(q) instanceof MelterPartBE pb) { pb.ctrl = base; pb.setChanged(); }
        }
        l.playSound(null, base, SoundEvents.ANVIL_PLACE, SoundSource.BLOCKS, 0.8f, 0.8f);
        if (pl == null || !pl.getAbilities().instabuild) c.getItemInHand().shrink(1);
        return InteractionResult.CONSUME;
    }

    private static InteractionResult fail(Player pl, Level l) {
        if (pl != null && !l.isClientSide) pl.displayClientMessage(Component.translatable("msg.zaiacrusher.melter_space"), true);
        return InteractionResult.FAIL;
    }
}

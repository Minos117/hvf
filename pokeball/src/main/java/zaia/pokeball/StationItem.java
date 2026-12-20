package zaia.pokeball;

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

/** places the controller where you click; the plot stretches 3 blocks away from you and 2 blocks wide */
public class StationItem extends BlockItem {
    public StationItem(Block b, Properties p) { super(b, p); }

    @Override public InteractionResult useOn(UseOnContext c) {
        Level l = c.getLevel();
        BlockPos base = new BlockPlaceContext(c).getClickedPos();
        Player pl = c.getPlayer();
        int k = c.getHorizontalDirection().get2DDataValue();
        if (!place(l, base, k, pl)) return InteractionResult.FAIL;
        if (!l.isClientSide && (pl == null || !pl.getAbilities().instabuild)) c.getItemInHand().shrink(1);
        return InteractionResult.sidedSuccess(l.isClientSide);
    }

    /** also used by the automatic test */
    public boolean place(Level l, BlockPos base, int k, Player pl) {
        for (int x = 0; x < 2; x++) for (int z = 0; z < 3; z++) for (int y = 0; y < 2; y++) {
            int[] o = Kind.rotI(k, x, z);
            BlockPos q = base.offset(o[0], y, o[1]);
            if (!l.getBlockState(q).canBeReplaced() || q.getY() >= l.getMaxBuildHeight()) {
                if (pl != null && !l.isClientSide) pl.displayClientMessage(Component.translatable("msg.zaiapokeball.station_space"), true);
                return false;
            }
        }
        if (l.isClientSide) return true;
        l.setBlock(base, getBlock().defaultBlockState().setValue(StationBlock.ROT, k), 3);
        for (int x = 0; x < 2; x++) for (int z = 0; z < 3; z++) for (int y = 0; y < 2; y++) {
            if (x == 0 && z == 0 && y == 0) continue;
            int[] o = Kind.rotI(k, x, z);
            BlockPos q = base.offset(o[0], y, o[1]);
            int shape = y == 0 ? 0 : (x == 0 && z == 0 ? 1 : 2);
            l.setBlock(q, ZaiaPokeball.STATION_PART.get().defaultBlockState().setValue(StationPart.SHAPE, shape).setValue(StationBlock.ROT, k), 3);
            if (l.getBlockEntity(q) instanceof StationPart.PartBE pb) { pb.ctrl = base; pb.setChanged(); }
        }
        l.playSound(null, base, SoundEvents.WOOD_PLACE, SoundSource.BLOCKS, 1f, 0.8f);
        return true;
    }
}

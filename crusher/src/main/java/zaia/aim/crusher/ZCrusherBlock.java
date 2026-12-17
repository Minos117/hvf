package zaia.aim.crusher;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;

public class ZCrusherBlock extends BaseEntityBlock {
    public ZCrusherBlock() {
        super(Properties.of().mapColor(MapColor.STONE).strength(3.5f).requiresCorrectToolForDrops().sound(SoundType.METAL));
    }

    @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new ZCrusherBE(pos, s); }

    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        return l.isClientSide ? null : createTickerHelper(t, ZaiaCrusher.CRUSHER_BE.get(), ZCrusherBE::tick);
    }

    @Override
    public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult r) {
        if (net.minecraftforge.fluids.FluidUtil.interactWithFluidHandler(pl, h, l, p, r.getDirection())) return InteractionResult.sidedSuccess(l.isClientSide);
        if (l.isClientSide) return InteractionResult.SUCCESS;
        if (l.getBlockEntity(p) instanceof ZCrusherBE be) pl.openMenu(be);
        return InteractionResult.CONSUME;
    }

    @Override
    public void onRemove(BlockState s, Level l, BlockPos p, BlockState n, boolean moved) {
        if (!s.is(n.getBlock()) && l.getBlockEntity(p) instanceof ZCrusherBE be) {
            Containers.dropContents(l, p, be);
            l.updateNeighbourForOutputSignal(p, this);
        }
        super.onRemove(s, l, p, n, moved);
    }
}

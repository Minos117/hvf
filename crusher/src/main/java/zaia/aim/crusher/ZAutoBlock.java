package zaia.aim.crusher;

import net.minecraft.core.BlockPos;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;

public abstract class ZAutoBlock extends BaseEntityBlock {
    protected ZAutoBlock() {
        super(Properties.of().mapColor(MapColor.STONE).strength(2.5f).requiresCorrectToolForDrops().sound(SoundType.STONE).noOcclusion());
    }

    @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }

    @Override
    public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult r) {
        if (net.minecraftforge.fluids.FluidUtil.interactWithFluidHandler(pl, h, l, p, r.getDirection())) return InteractionResult.sidedSuccess(l.isClientSide);
        if (l.isClientSide) return InteractionResult.SUCCESS;
        if (l.getBlockEntity(p) instanceof ZAutoBE be) pl.openMenu(be);
        return InteractionResult.CONSUME;
    }

    @Override
    public void onRemove(BlockState s, Level l, BlockPos p, BlockState n, boolean moved) {
        if (!s.is(n.getBlock()) && l.getBlockEntity(p) instanceof ZAutoBE be) {
            Containers.dropContents(l, p, be);
            for (var st : be.pending) Containers.dropItemStack(l, p.getX(), p.getY(), p.getZ(), st);
            l.updateNeighbourForOutputSignal(p, this);
        }
        super.onRemove(s, l, p, n, moved);
    }

    /** hammer face points at the block it was placed against (sneak + empty hand turns it) */
    public static class AutoHammer extends ZAutoBlock {
        public static final DirectionProperty FACING = net.minecraft.world.level.block.state.properties.BlockStateProperties.HORIZONTAL_FACING;
        public AutoHammer() { registerDefaultState(stateDefinition.any().setValue(FACING, net.minecraft.core.Direction.NORTH)); }
        @Override protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> b) { b.add(FACING); }
        @Override public BlockState getStateForPlacement(BlockPlaceContext c) {
            net.minecraft.core.Direction f = c.getClickedFace().getAxis().isHorizontal() ? c.getClickedFace().getOpposite() : c.getHorizontalDirection();
            return defaultBlockState().setValue(FACING, f);
        }
        @Override public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult r) {
            if (pl.isShiftKeyDown() && pl.getItemInHand(h).isEmpty()) {
                if (!l.isClientSide) l.setBlock(p, s.setValue(FACING, s.getValue(FACING).getClockWise()), 3);
                return InteractionResult.sidedSuccess(l.isClientSide);
            }
            return super.use(s, l, p, pl, h, r);
        }
        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new ZAutoBE.Hammer(pos, s); }
        @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
            return l.isClientSide ? null : createTickerHelper(t, ZaiaCrusher.HAMMER_BE.get(), ZAutoBE::tick);
        }
        @Override public BlockState rotate(BlockState s, net.minecraft.world.level.block.Rotation r) { return s.setValue(FACING, r.rotate(s.getValue(FACING))); }
        @Override public BlockState mirror(BlockState s, net.minecraft.world.level.block.Mirror m) { return s.rotate(m.getRotation(s.getValue(FACING))); }
    }

    public static class AutoSieve extends ZAutoBlock {
        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new ZAutoBE.Sieve(pos, s); }
        @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
            return l.isClientSide ? null : createTickerHelper(t, ZaiaCrusher.SIEVE_BE.get(), ZAutoBE::tick);
        }
    }

    public static class LavaFurnace extends ZAutoBlock {
        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new ZAutoBE.LavaFurnace(pos, s); }
        @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
            return l.isClientSide ? null : createTickerHelper(t, ZaiaCrusher.FURNACE_BE.get(), ZAutoBE::tick);
        }
        @Override public int getLightEmission(BlockState s, net.minecraft.world.level.BlockGetter g, BlockPos p) { return g.getBlockEntity(p) instanceof ZAutoBE be && be.isBurning() ? 13 : 0; }
    }
}

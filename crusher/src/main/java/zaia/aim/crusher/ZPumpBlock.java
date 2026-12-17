package zaia.aim.crusher;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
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

/** Suction pipe: the dark face sucks fluid in (from a source block or a tank), it is pushed out of every other side. */
public class ZPumpBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = net.minecraft.world.level.block.state.properties.BlockStateProperties.FACING;

    public ZPumpBlock() {
        super(Properties.of().mapColor(MapColor.METAL).strength(2.5f).requiresCorrectToolForDrops().sound(SoundType.METAL));
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.NORTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> b) { b.add(FACING); }
    @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }

    /** the suction face points at the block it was placed against */
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getClickedFace().getOpposite()); }

    @Override
    public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult r) {
        if (pl.isShiftKeyDown() && pl.getItemInHand(h).isEmpty()) {
            if (!l.isClientSide) l.setBlock(p, s.setValue(FACING, Direction.values()[(s.getValue(FACING).ordinal() + 1) % 6]), 3);
            return InteractionResult.sidedSuccess(l.isClientSide);
        }
        return InteractionResult.PASS;
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new ZPumpBE(pos, s); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        return l.isClientSide ? null : createTickerHelper(t, ZaiaCrusher.PUMP_BE.get(), ZPumpBE::tick);
    }
    @Override public BlockState rotate(BlockState s, net.minecraft.world.level.block.Rotation r) { return s.setValue(FACING, r.rotate(s.getValue(FACING))); }
}

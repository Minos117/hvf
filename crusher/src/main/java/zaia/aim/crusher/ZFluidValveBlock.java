package zaia.aim.crusher;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BooleanProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Valve: a straight piece of the fluid line that can be opened and closed (right click, or the Pipe Wrench). */
public class ZFluidValveBlock extends Block implements ZLine {
    public static final net.minecraft.world.level.block.state.properties.EnumProperty<Direction.Axis> AXIS = net.minecraft.world.level.block.state.properties.EnumProperty.create("axis", Direction.Axis.class);
    public static final BooleanProperty OPEN = BooleanProperty.create("open");
    private static final VoxelShape[] SHAPE = {
            Block.box(0, 4.5, 4.5, 16, 14.5, 11.5), Block.box(4.5, 0, 4.5, 11.5, 16, 11.5), Block.box(4.5, 4.5, 0, 11.5, 14.5, 16)};

    public ZFluidValveBlock() {
        super(Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(1.5f).sound(SoundType.COPPER).noOcclusion().forceSolidOn());
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.Z).setValue(OPEN, true));
    }

    /** water / lava must never wash a pipe away, even a lone hub that is smaller than a solid block */
    @Override public boolean canBeReplaced(BlockState s, net.minecraft.world.level.material.Fluid f) { return false; }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(AXIS, OPEN); }
    @Override public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) { return SHAPE[s.getValue(AXIS).ordinal()]; }
    @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(AXIS, c.getClickedFace().getAxis()); }

    BlockState toggle(BlockState s) { return s.setValue(OPEN, !s.getValue(OPEN)); }

    @Override
    public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult r) {
        if (!l.isClientSide) {
            l.setBlock(p, toggle(s), 3);
            l.playSound(null, p, net.minecraft.sounds.SoundEvents.LEVER_CLICK, net.minecraft.sounds.SoundSource.BLOCKS, 0.5f, s.getValue(OPEN) ? 0.5f : 0.6f);
        }
        return InteractionResult.sidedSuccess(l.isClientSide);
    }
}

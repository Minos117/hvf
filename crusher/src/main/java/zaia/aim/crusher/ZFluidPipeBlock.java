package zaia.aim.crusher;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.LiquidBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.capabilities.ForgeCapabilities;

/**
 * Fluid pipe: a straight piece. It is placed along one axis and only joins pieces lying in the same line (pipes, valves) or a tank at its ends.
 * An end next to a tank is PUSH (delivers) by default, PULL sucks out of the tank or a fluid source block; the Pipe Wrench cycles it.
 */
public class ZFluidPipeBlock extends Block implements EntityBlock, ZLine {
    public static final EnumProperty<Direction.Axis> AXIS = EnumProperty.create("axis", Direction.Axis.class);
    public static final EnumProperty<ZPipeMode> NEG = EnumProperty.create("neg", ZPipeMode.class), POS = EnumProperty.create("pos", ZPipeMode.class);
    private static final VoxelShape[] SHAPE = {
            Block.box(0, 5, 5, 16, 11, 11), Block.box(5, 0, 5, 11, 16, 11), Block.box(5, 5, 0, 11, 11, 16)};

    public ZFluidPipeBlock() {
        super(Properties.of().mapColor(MapColor.COLOR_ORANGE).strength(1.0f).sound(SoundType.COPPER).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(AXIS, Direction.Axis.Z).setValue(NEG, ZPipeMode.NONE).setValue(POS, ZPipeMode.NONE));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(AXIS, NEG, POS); }
    @Override public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) { return SHAPE[s.getValue(AXIS).ordinal()]; }

    public static EnumProperty<ZPipeMode> endProp(Direction d) { return d.getAxisDirection() == Direction.AxisDirection.NEGATIVE ? NEG : POS; }

    public static boolean isLine(BlockState s, Direction.Axis a) {
        return s.getBlock() instanceof ZLine && s.getValue(AXIS) == a;
    }

    /** an end that touches something that holds fluid: a tank (handler) or a fluid source block */
    static boolean isTank(LevelAccessor l, BlockPos p, Direction towardPipe) {
        BlockEntity be = l.getBlockEntity(p);
        return be != null && be.getCapability(ForgeCapabilities.FLUID_HANDLER, towardPipe).isPresent();
    }
    static boolean isSource(LevelAccessor l, BlockPos p) {
        BlockState bs = l.getBlockState(p);
        return bs.getBlock() instanceof LiquidBlock && bs.getFluidState().isSource();
    }

    static ZPipeMode computeEnd(LevelAccessor l, BlockPos pos, Direction dir, Direction.Axis axis, ZPipeMode cur) {
        BlockPos np = pos.relative(dir);
        if (isLine(l.getBlockState(np), axis)) return ZPipeMode.CONN;
        if (isTank(l, np, dir.getOpposite())) return cur == ZPipeMode.PULL || cur == ZPipeMode.PUSH || cur == ZPipeMode.OFF ? cur : ZPipeMode.PUSH;
        if (isSource(l, np)) return cur == ZPipeMode.OFF ? ZPipeMode.OFF : ZPipeMode.PULL;
        return ZPipeMode.NONE;
    }

    static BlockState refresh(BlockState s, LevelAccessor l, BlockPos pos) {
        Direction.Axis a = s.getValue(AXIS);
        for (Direction.AxisDirection ad : Direction.AxisDirection.values()) {
            Direction d = Direction.fromAxisAndDirection(a, ad);
            EnumProperty<ZPipeMode> p = endProp(d);
            s = s.setValue(p, computeEnd(l, pos, d, a, s.getValue(p)));
        }
        return s;
    }

    /** placed against a piece of the line it continues that line; otherwise it runs away from the clicked face */
    static Direction.Axis placeAxis(BlockPlaceContext c) {
        BlockState behind = c.getLevel().getBlockState(c.getClickedPos().relative(c.getClickedFace().getOpposite()));
        if (behind.getBlock() instanceof ZLine) return behind.getValue(AXIS);
        return c.getClickedFace().getAxis();
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        return refresh(defaultBlockState().setValue(AXIS, placeAxis(c)), c.getLevel(), c.getClickedPos());
    }

    @Override public BlockState updateShape(BlockState s, Direction dir, BlockState ns, LevelAccessor l, BlockPos pos, BlockPos npos) { return refresh(s, l, pos); }

    @Override
    public void neighborChanged(BlockState s, Level l, BlockPos pos, Block b, BlockPos from, boolean moved) {
        BlockState n = refresh(s, l, pos);
        if (n != s) l.setBlock(pos, n, 3);
    }

    /** wrench on an end: PUSH -> PULL -> OFF -> PUSH (source block: PULL <-> OFF) */
    BlockState cycle(BlockState s, LevelAccessor l, BlockPos pos, Direction side) {
        if (side.getAxis() != s.getValue(AXIS)) return s;
        EnumProperty<ZPipeMode> p = endProp(side);
        ZPipeMode cur = s.getValue(p);
        if (cur == ZPipeMode.NONE || cur == ZPipeMode.CONN) return s;
        ZPipeMode n = switch (cur) { case PUSH -> ZPipeMode.PULL; case PULL -> isSource(l, pos.relative(side)) ? ZPipeMode.OFF : ZPipeMode.OFF; default -> isSource(l, pos.relative(side)) ? ZPipeMode.PULL : ZPipeMode.PUSH; };
        return s.setValue(p, n);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new ZFluidPipeBE(pos, s); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        return l.isClientSide || t != ZaiaCrusher.FPIPE_BE.get() ? null : (lv, p, st, be) -> ZFluidPipeBE.tick(lv, p, st);
    }

    @Override public BlockState rotate(BlockState s, net.minecraft.world.level.block.Rotation r) {
        if (r == net.minecraft.world.level.block.Rotation.CLOCKWISE_90 || r == net.minecraft.world.level.block.Rotation.COUNTERCLOCKWISE_90) {
            Direction.Axis a = s.getValue(AXIS);
            if (a == Direction.Axis.X) return s.setValue(AXIS, Direction.Axis.Z);
            if (a == Direction.Axis.Z) return s.setValue(AXIS, Direction.Axis.X);
        }
        return s;
    }
}

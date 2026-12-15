package zaia.aim.crusher;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.LevelReader;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.capabilities.ForgeCapabilities;

import java.util.HashMap;
import java.util.Map;

/** Item pipe: connects to neighbouring pipes and inventories. Sides are set with the Pipe Wrench. */
public class ZPipeBlock extends Block {
    public static final EnumProperty<ZPipeMode>[] SIDE = sides();
    private static final VoxelShape CORE = Block.box(4, 4, 4, 12, 12, 12);
    private static final VoxelShape[] ARM = new VoxelShape[6];
    static {
        ARM[Direction.NORTH.get3DDataValue()] = Block.box(5, 5, 0, 11, 11, 4);
        ARM[Direction.SOUTH.get3DDataValue()] = Block.box(5, 5, 12, 11, 11, 16);
        ARM[Direction.WEST.get3DDataValue()] = Block.box(0, 5, 5, 4, 11, 11);
        ARM[Direction.EAST.get3DDataValue()] = Block.box(12, 5, 5, 16, 11, 11);
        ARM[Direction.DOWN.get3DDataValue()] = Block.box(5, 0, 5, 11, 4, 11);
        ARM[Direction.UP.get3DDataValue()] = Block.box(5, 12, 5, 11, 16, 11);
    }
    private final Map<BlockState, VoxelShape> shapes = new java.util.concurrent.ConcurrentHashMap<>();

    @SuppressWarnings("unchecked")
    private static EnumProperty<ZPipeMode>[] sides() {
        EnumProperty<ZPipeMode>[] a = new EnumProperty[6];
        for (Direction d : Direction.values()) a[d.get3DDataValue()] = EnumProperty.create(d.getName(), ZPipeMode.class);
        return a;
    }

    public ZPipeBlock() {
        super(Properties.of().mapColor(MapColor.METAL).strength(1.0f).sound(SoundType.METAL).noOcclusion());
        BlockState s = stateDefinition.any();
        for (EnumProperty<ZPipeMode> p : SIDE) s = s.setValue(p, ZPipeMode.NONE);
        registerDefaultState(s);
    }

    /** what a freshly connected inventory side starts as: plain pipes deliver, extractors pull */
    protected ZPipeMode inventoryDefault() { return ZPipeMode.CONN; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        for (EnumProperty<ZPipeMode> p : SIDE) b.add(p);
    }

    public static boolean hasInventory(LevelAccessor l, BlockPos p, Direction side) {
        BlockEntity be = l.getBlockEntity(p);
        return be != null && !(be instanceof ZExtractorBE) && be.getCapability(ForgeCapabilities.ITEM_HANDLER, side).isPresent();
    }

    public ZPipeMode computeSide(LevelAccessor l, BlockPos pos, Direction dir, ZPipeMode cur) {
        if (cur == ZPipeMode.OFF) return ZPipeMode.OFF;
        BlockPos np = pos.relative(dir);
        BlockState ns = l.getBlockState(np);
        if (ns.getBlock() instanceof ZPipeBlock) return ns.getValue(SIDE[dir.getOpposite().get3DDataValue()]) == ZPipeMode.OFF ? ZPipeMode.NONE : ZPipeMode.CONN;
        if (hasInventory(l, np, dir.getOpposite())) return cur == ZPipeMode.CONN || cur == ZPipeMode.PULL ? cur : inventoryDefault();
        return ZPipeMode.NONE;
    }

    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        BlockState s = defaultBlockState();
        for (Direction d : Direction.values()) s = s.setValue(SIDE[d.get3DDataValue()], computeSide(c.getLevel(), c.getClickedPos(), d, ZPipeMode.NONE));
        return s;
    }

    @Override
    public BlockState updateShape(BlockState s, Direction dir, BlockState ns, LevelAccessor l, BlockPos pos, BlockPos npos) {
        EnumProperty<ZPipeMode> p = SIDE[dir.get3DDataValue()];
        return s.setValue(p, computeSide(l, pos, dir, s.getValue(p)));
    }

    @Override
    public void neighborChanged(BlockState s, net.minecraft.world.level.Level l, BlockPos pos, Block b, BlockPos from, boolean moved) {
        // inventories appear without a shape update (block entities placed later), so re-check every side
        BlockState n = s;
        for (Direction d : Direction.values()) {
            EnumProperty<ZPipeMode> p = SIDE[d.get3DDataValue()];
            n = n.setValue(p, computeSide(l, pos, d, n.getValue(p)));
        }
        if (n != s) l.setBlock(pos, n, 3);
    }

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
        return shapes.computeIfAbsent(s, st -> {
            VoxelShape v = CORE;
            for (Direction d : Direction.values()) if (st.getValue(SIDE[d.get3DDataValue()]) != ZPipeMode.NONE) v = Shapes.or(v, ARM[d.get3DDataValue()]);
            return v;
        });
    }

    /** Wrench click: cycle one side. Returns the new state. */
    public BlockState cycle(BlockState s, LevelAccessor l, BlockPos pos, Direction dir) {
        EnumProperty<ZPipeMode> p = SIDE[dir.get3DDataValue()];
        ZPipeMode cur = s.getValue(p);
        ZPipeMode next = switch (cur) {
            case OFF -> ZPipeMode.NONE;                       // recompute below
            case PULL -> ZPipeMode.CONN;
            case CONN -> hasInventory(l, pos.relative(dir), dir.getOpposite()) && canPull() ? ZPipeMode.OFF : ZPipeMode.OFF;
            default -> ZPipeMode.OFF;
        };
        if (cur == ZPipeMode.OFF) next = computeSide(l, pos, dir, ZPipeMode.NONE);
        return s.setValue(p, next);
    }

    protected boolean canPull() { return false; }

    /** extractor: pull -> deliver -> off -> pull */
    public static class Extractor extends ZPipeBlock implements net.minecraft.world.level.block.EntityBlock {
        @Override protected ZPipeMode inventoryDefault() { return ZPipeMode.PULL; }
        @Override protected boolean canPull() { return true; }

        @Override
        public BlockState cycle(BlockState s, LevelAccessor l, BlockPos pos, Direction dir) {
            EnumProperty<ZPipeMode> p = SIDE[dir.get3DDataValue()];
            boolean inv = hasInventory(l, pos.relative(dir), dir.getOpposite());
            ZPipeMode cur = s.getValue(p);
            if (!inv) return super.cycle(s, l, pos, dir);
            return s.setValue(p, switch (cur) { case PULL -> ZPipeMode.CONN; case CONN -> ZPipeMode.OFF; default -> ZPipeMode.PULL; });
        }

        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new ZExtractorBE(pos, s); }

        @Override
        public <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(net.minecraft.world.level.Level l, BlockState s, net.minecraft.world.level.block.entity.BlockEntityType<T> t) {
            return l.isClientSide || t != ZaiaCrusher.EXTRACTOR_BE.get() ? null : (lv, p, st, be) -> ZExtractorBE.tick(lv, p, st, (ZExtractorBE) be);
        }

        @Override
        public net.minecraft.world.InteractionResult use(BlockState s, net.minecraft.world.level.Level l, BlockPos p, net.minecraft.world.entity.player.Player pl, net.minecraft.world.InteractionHand h, net.minecraft.world.phys.BlockHitResult r) {
            if (l.isClientSide) return net.minecraft.world.InteractionResult.SUCCESS;
            if (l.getBlockEntity(p) instanceof ZExtractorBE be) pl.openMenu(be);
            return net.minecraft.world.InteractionResult.CONSUME;
        }

        @Override
        public void onRemove(BlockState s, net.minecraft.world.level.Level l, BlockPos p, BlockState n, boolean moved) {
            if (!s.is(n.getBlock()) && l.getBlockEntity(p) instanceof ZExtractorBE be) be.dropFlights();
            super.onRemove(s, l, p, n, moved);
        }
    }
}

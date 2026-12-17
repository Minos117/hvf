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
public class ZPipeBlock extends Block implements net.minecraft.world.level.block.EntityBlock {
    public static final EnumProperty<ZPipeMode>[] SIDE = sides();
    static final VoxelShape CORE = Block.box(5, 5, 5, 11, 11, 11);
    static final VoxelShape[] ARM = new VoxelShape[6];
    static {
        ARM[Direction.NORTH.get3DDataValue()] = Block.box(5.5, 5.5, 0, 10.5, 10.5, 5);
        ARM[Direction.SOUTH.get3DDataValue()] = Block.box(5.5, 5.5, 11, 10.5, 10.5, 16);
        ARM[Direction.WEST.get3DDataValue()] = Block.box(0, 5.5, 5.5, 5, 10.5, 10.5);
        ARM[Direction.EAST.get3DDataValue()] = Block.box(11, 5.5, 5.5, 16, 10.5, 10.5);
        ARM[Direction.DOWN.get3DDataValue()] = Block.box(5.5, 0, 5.5, 10.5, 5, 10.5);
        ARM[Direction.UP.get3DDataValue()] = Block.box(5.5, 11, 5.5, 10.5, 16, 10.5);
    }
    private final Map<BlockState, VoxelShape> shapes = new java.util.concurrent.ConcurrentHashMap<>();

    @SuppressWarnings("unchecked")
    private static EnumProperty<ZPipeMode>[] sides() {
        EnumProperty<ZPipeMode>[] a = new EnumProperty[6];
        for (Direction d : Direction.values()) a[d.get3DDataValue()] = EnumProperty.create(d.getName(), ZPipeMode.class);
        return a;
    }

    public ZPipeBlock() {
        super(Properties.of().mapColor(MapColor.METAL).strength(1.0f).sound(SoundType.METAL).noOcclusion().forceSolidOn());
        BlockState s = stateDefinition.any();
        for (EnumProperty<ZPipeMode> p : SIDE) s = s.setValue(p, ZPipeMode.NONE);
        registerDefaultState(s);
    }

    /** water / lava must never wash a pipe away, even a lone hub that is smaller than a solid block */
    @Override public boolean canBeReplaced(BlockState s, net.minecraft.world.level.material.Fluid f) { return false; }

    /** what a freshly connected inventory side starts as: plain pipes deliver, extractors pull */
    protected ZPipeMode inventoryDefault() { return ZPipeMode.PUSH; }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) {
        for (EnumProperty<ZPipeMode> p : SIDE) b.add(p);
    }

    public static boolean hasInventory(LevelAccessor l, BlockPos p, Direction side) {
        BlockEntity be = l.getBlockEntity(p);
        return be != null && !(be instanceof ZExtractorBE) && (be.getCapability(ForgeCapabilities.ITEM_HANDLER, side).isPresent());
    }

    public ZPipeMode computeSide(LevelAccessor l, BlockPos pos, Direction dir, ZPipeMode cur) {
        if (cur == ZPipeMode.OFF) return ZPipeMode.OFF;
        BlockPos np = pos.relative(dir);
        BlockState ns = l.getBlockState(np);
        if (ns.getBlock() instanceof ZPipeBlock) return ns.getValue(SIDE[dir.getOpposite().get3DDataValue()]) == ZPipeMode.OFF ? ZPipeMode.NONE : ZPipeMode.CONN;
        if (hasInventory(l, np, dir.getOpposite())) return cur == ZPipeMode.PUSH || cur == ZPipeMode.PULL ? cur : inventoryDefault();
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
            for (Direction d : Direction.values()) if (st.getValue(SIDE[d.get3DDataValue()]) != ZPipeMode.NONE && st.getValue(SIDE[d.get3DDataValue()]) != ZPipeMode.OFF) v = Shapes.or(v, ARM[d.get3DDataValue()]);
            return v;
        });
    }

    /** Wrench click: cycle one side. Next to an inventory: deliver -> pull -> off. */
    public BlockState cycle(BlockState s, LevelAccessor l, BlockPos pos, Direction dir) {
        EnumProperty<ZPipeMode> p = SIDE[dir.get3DDataValue()];
        ZPipeMode cur = s.getValue(p);
        if (cur == ZPipeMode.OFF) return s.setValue(p, computeSide(l, pos, dir, ZPipeMode.NONE));
        if (cur == ZPipeMode.PUSH) return s.setValue(p, ZPipeMode.PULL);
        return s.setValue(p, ZPipeMode.OFF);
    }

    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new ZExtractorBE(pos, s); }

    @Override
    public <T extends BlockEntity> net.minecraft.world.level.block.entity.BlockEntityTicker<T> getTicker(net.minecraft.world.level.Level l, BlockState s, net.minecraft.world.level.block.entity.BlockEntityType<T> t) {
        return l.isClientSide || t != ZaiaCrusher.EXTRACTOR_BE.get() ? null : (lv, p, st, be) -> ZExtractorBE.tick(lv, p, st, (ZExtractorBE) be);
    }

    @Override
    public void onRemove(BlockState s, net.minecraft.world.level.Level l, BlockPos p, BlockState n, boolean moved) {
        if (!s.is(n.getBlock()) && l.getBlockEntity(p) instanceof ZExtractorBE be) be.dropFlights();
        super.onRemove(s, l, p, n, moved);
    }

    /** extractor: pull -> deliver -> off -> pull */
    public static class Extractor extends ZPipeBlock implements net.minecraft.world.level.block.EntityBlock {
        @Override protected ZPipeMode inventoryDefault() { return ZPipeMode.PULL; }

        @Override
        public BlockState cycle(BlockState s, LevelAccessor l, BlockPos pos, Direction dir) {
            EnumProperty<ZPipeMode> p = SIDE[dir.get3DDataValue()];
            boolean inv = hasInventory(l, pos.relative(dir), dir.getOpposite());
            ZPipeMode cur = s.getValue(p);
            if (!inv) return super.cycle(s, l, pos, dir);
            return s.setValue(p, switch (cur) { case PULL -> ZPipeMode.PUSH; case PUSH -> ZPipeMode.OFF; default -> ZPipeMode.PULL; });
        }

        @Override
        public net.minecraft.world.InteractionResult use(BlockState s, net.minecraft.world.level.Level l, BlockPos p, net.minecraft.world.entity.player.Player pl, net.minecraft.world.InteractionHand h, net.minecraft.world.phys.BlockHitResult r) {
            if (l.isClientSide) return net.minecraft.world.InteractionResult.SUCCESS;
            if (l.getBlockEntity(p) instanceof ZExtractorBE be) pl.openMenu(be);
            return net.minecraft.world.InteractionResult.CONSUME;
        }
    }
}

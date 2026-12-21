package zaia.bench;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import org.jetbrains.annotations.Nullable;

/** 2 wide x 2 high x 1 deep. PART bit0 = right column, bit1 = top row (seen from the front). */
public class BenchBlock extends Block {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 3);

    /** which recipes this bench shows: 0 weapons, 1 armor, 2 tools, 3 blocks and materials */
    public final int kind;

    public BenchBlock() { this(0); }

    public BenchBlock(int kind) {
        super(Properties.of().mapColor(MapColor.WOOD).strength(2.5f, 6f).sound(SoundType.WOOD).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(PART, 0));
        this.kind = kind;
    }

    @Override
    protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, PART); }

    static BlockPos posOf(BlockPos origin, Direction facing, int part) {
        Direction right = facing.getCounterClockWise();
        BlockPos p = origin;
        if ((part & 1) != 0) p = p.relative(right);
        if ((part & 2) != 0) p = p.above();
        return p;
    }

    static BlockPos origin(BlockState s, BlockPos p) {
        Direction right = s.getValue(FACING).getCounterClockWise();
        int part = s.getValue(PART);
        if ((part & 1) != 0) p = p.relative(right.getOpposite());
        if ((part & 2) != 0) p = p.below();
        return p;
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        Direction f = c.getHorizontalDirection().getOpposite();
        Level l = c.getLevel();
        BlockPos o = c.getClickedPos();
        for (int i = 0; i < 4; i++) {
            BlockPos p = posOf(o, f, i);
            if (!l.isInWorldBounds(p) || !l.getBlockState(p).canBeReplaced(c)) return null;
        }
        return defaultBlockState().setValue(FACING, f).setValue(PART, 0);
    }

    @Override
    public void setPlacedBy(Level l, BlockPos p, BlockState s, @Nullable LivingEntity e, ItemStack st) {
        if (l.isClientSide) return;
        Direction f = s.getValue(FACING);
        for (int i = 1; i < 4; i++) l.setBlock(posOf(p, f, i), s.setValue(PART, i), 3);
    }

    @Override
    public BlockState updateShape(BlockState s, Direction d, BlockState n, LevelAccessor l, BlockPos p, BlockPos np) {
        Direction f = s.getValue(FACING);
        BlockPos o = origin(s, p);
        int me = s.getValue(PART);
        for (int i = 0; i < 4; i++) {
            if (i == me || !posOf(o, f, i).equals(np)) continue;
            if (!(n.is(this) && n.getValue(FACING) == f && n.getValue(PART) == i)) return Blocks.AIR.defaultBlockState();
        }
        return s;
    }

    @Override
    public void playerWillDestroy(Level l, BlockPos p, BlockState s, Player pl) {
        if (!l.isClientSide && !pl.isCreative() && s.getValue(PART) != 0) popResource(l, p, new ItemStack(asItem()));
        super.playerWillDestroy(l, p, s, pl);
    }

    @Override
    public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult r) {
        if (l.isClientSide) return InteractionResult.SUCCESS;
        if (pl instanceof ServerPlayer sp) Service.open(sp, origin(s, p));
        return InteractionResult.CONSUME;
    }
}

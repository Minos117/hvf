package zaia.bench;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

/** 2 wide x 1 high x 1 deep storage vault. PART 0 = left half (origin, from the front), PART 1 = right half. */
public class VaultBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final IntegerProperty PART = IntegerProperty.create("part", 0, 1);
    private static final VoxelShape SHAPE = box(0, 0, 0, 16, 15, 16);

    public VaultBlock() {
        super(Properties.of().mapColor(MapColor.WOOD).strength(3f, 8f).sound(SoundType.WOOD).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(PART, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> b) { b.add(FACING, PART); }
    @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.ENTITYBLOCK_ANIMATED; }
    @Override public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) { return SHAPE; }

    static BlockPos posOf(BlockPos origin, Direction facing, int part) {
        return part == 0 ? origin : origin.relative(facing.getCounterClockWise());
    }

    static BlockPos origin(BlockState s, BlockPos p) {
        return s.getValue(PART) == 0 ? p : p.relative(s.getValue(FACING).getClockWise());
    }

    @Nullable
    @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        Direction f = c.getHorizontalDirection().getOpposite();
        Level l = c.getLevel();
        BlockPos o = c.getClickedPos();
        for (int i = 0; i < 2; i++) {
            BlockPos p = posOf(o, f, i);
            if (!l.isInWorldBounds(p) || !l.getBlockState(p).canBeReplaced(c)) return null;
        }
        return defaultBlockState().setValue(FACING, f).setValue(PART, 0);
    }

    @Override
    public void setPlacedBy(Level l, BlockPos p, BlockState s, @Nullable LivingEntity e, ItemStack st) {
        if (l.isClientSide) return;
        l.setBlock(posOf(p, s.getValue(FACING), 1), s.setValue(PART, 1), 3);
    }

    @Override
    public BlockState updateShape(BlockState s, Direction d, BlockState n, LevelAccessor l, BlockPos p, BlockPos np) {
        int me = s.getValue(PART);
        BlockPos other = me == 0 ? posOf(p, s.getValue(FACING), 1) : origin(s, p);
        if (!other.equals(np)) return s;
        if (n.is(this) && n.getValue(FACING) == s.getValue(FACING) && n.getValue(PART) == 1 - me) return s;
        return Blocks.AIR.defaultBlockState();
    }

    /** breaking the right half breaks the origin first so the contents drop with it */
    @Override
    public void playerWillDestroy(Level l, BlockPos p, BlockState s, Player pl) {
        if (!l.isClientSide && s.getValue(PART) == 1) l.destroyBlock(origin(s, p), !pl.isCreative());
        super.playerWillDestroy(l, p, s, pl);
    }

    @Override
    public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult r) {
        if (l.isClientSide) return InteractionResult.SUCCESS;
        BlockPos o = origin(s, p);
        if (pl instanceof ServerPlayer sp && l.getBlockEntity(o) instanceof VaultBE be && be.origin())
            NetworkHooks.openScreen(sp, new SimpleMenuProvider((id, inv, pp) -> new VaultMenu(id, inv, be), Component.translatable("block.zaiabench.vault")), b -> b.writeBlockPos(o));
        return InteractionResult.CONSUME;
    }

    @Nullable @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new VaultBE(p, s); }

    @Nullable
    @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        return l.isClientSide ? createTickerHelper(t, Bench.VAULT_BE.get(), VaultBE::tick) : null;
    }
}

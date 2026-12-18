package zaia.gadgets;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.LevelAccessor;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.BlockStateProperties;
import net.minecraft.world.level.block.state.properties.DirectionProperty;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.block.state.properties.EnumProperty;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

/** 1 wide x 2 high charging station: put a Fusion Core or Drone Battery inside, feed it FE from a generator next to it. */
public class ChargerBlock extends BaseEntityBlock {
    public static final DirectionProperty FACING = HorizontalDirectionalBlock.FACING;
    public static final EnumProperty<DoubleBlockHalf> HALF = BlockStateProperties.DOUBLE_BLOCK_HALF;

    public ChargerBlock() {
        super(Properties.of().mapColor(MapColor.METAL).strength(4f, 8f).sound(SoundType.METAL).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(HALF, DoubleBlockHalf.LOWER));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(FACING, HALF); }
    @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }

    @Nullable @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        BlockPos p = c.getClickedPos();
        Level l = c.getLevel();
        if (p.getY() >= l.getMaxBuildHeight() - 1 || !l.getBlockState(p.above()).canBeReplaced(c)) return null;
        return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite());
    }

    @Override
    public void setPlacedBy(Level l, BlockPos p, BlockState s, @Nullable LivingEntity e, ItemStack st) {
        l.setBlock(p.above(), s.setValue(HALF, DoubleBlockHalf.UPPER), 3);
    }

    @Override
    public BlockState updateShape(BlockState s, Direction d, BlockState n, LevelAccessor l, BlockPos p, BlockPos np) {
        DoubleBlockHalf h = s.getValue(HALF);
        if (d.getAxis() == Direction.Axis.Y && (h == DoubleBlockHalf.LOWER) == (d == Direction.UP)) {
            return n.is(this) && n.getValue(HALF) != h ? s : Blocks.AIR.defaultBlockState();
        }
        return s;
    }

    @Nullable @Override
    public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return s.getValue(HALF) == DoubleBlockHalf.LOWER ? new ChargerBE(p, s) : null; }

    @Nullable @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        return t == Reg.CHARGER_BE.get() ? (lv, p, st, be) -> ChargerBE.tick(lv, p, st, (ChargerBE) be) : null;
    }

    @Override
    public void playerWillDestroy(Level l, BlockPos p, BlockState s, Player pl) {
        if (!l.isClientSide && pl.isCreative() && s.getValue(HALF) == DoubleBlockHalf.UPPER) {
            BlockPos lo = p.below();
            if (l.getBlockState(lo).is(this)) l.setBlock(lo, Blocks.AIR.defaultBlockState(), 35);
        }
        super.playerWillDestroy(l, p, s, pl);
    }

    @Override
    public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult r) {
        if (l.isClientSide) return InteractionResult.SUCCESS;
        BlockPos lo = s.getValue(HALF) == DoubleBlockHalf.UPPER ? p.below() : p;
        if (!(l.getBlockEntity(lo) instanceof ChargerBE be) || h != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        ItemStack held = pl.getItemInHand(h);
        if (Charge.is(held) && be.item.isEmpty()) {
            be.item = held.split(1);
            be.setChanged();
        } else if (held.isEmpty() && !be.item.isEmpty()) {
            ItemHandlerHelper.giveItemToPlayer(pl, be.item);
            be.item = ItemStack.EMPTY;
            be.setChanged();
        } else {
            pl.displayClientMessage(be.item.isEmpty() ? Component.translatable("msg.zaiagadgets.chg_empty")
                    : Component.translatable("msg.zaiagadgets.chg_status", Charge.percent(be.item), be.buf.e), true);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void onRemove(BlockState s, Level l, BlockPos p, BlockState n, boolean moved) {
        if (!s.is(n.getBlock()) && l.getBlockEntity(p) instanceof ChargerBE be && !be.item.isEmpty()) Containers.dropItemStack(l, p.getX(), p.getY(), p.getZ(), be.item);
        super.onRemove(s, l, p, n, moved);
    }
}

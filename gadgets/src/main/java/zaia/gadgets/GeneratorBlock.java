package zaia.gadgets;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.network.chat.Component;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.BlockPlaceContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.HorizontalDirectionalBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.items.ItemHandlerHelper;
import org.jetbrains.annotations.Nullable;

/** Fusion generator: burns the charge of a Fusion Core, pushes FE into every neighbour that accepts it. */
public class GeneratorBlock extends BaseEntityBlock {
    public static final net.minecraft.world.level.block.state.properties.DirectionProperty FACING = HorizontalDirectionalBlock.FACING;

    public GeneratorBlock() {
        super(Properties.of().mapColor(MapColor.METAL).strength(4f, 8f).sound(SoundType.METAL).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> b) { b.add(FACING); }
    @Nullable @Override public BlockState getStateForPlacement(BlockPlaceContext c) { return defaultBlockState().setValue(FACING, c.getHorizontalDirection().getOpposite()); }
    @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }
    @Nullable @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new GeneratorBE(p, s); }

    @Nullable @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        return t == Reg.GENERATOR_BE.get() ? (lv, p, st, be) -> GeneratorBE.tick(lv, p, st, (GeneratorBE) be) : null;
    }

    @Override
    public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult r) {
        if (l.isClientSide) return InteractionResult.SUCCESS;
        if (!(l.getBlockEntity(p) instanceof GeneratorBE be) || h != InteractionHand.MAIN_HAND) return InteractionResult.PASS;
        ItemStack held = pl.getItemInHand(h);
        if (held.getItem() instanceof FusionCoreItem && be.core.isEmpty()) {
            be.core = held.split(1);
            be.setChanged();
            pl.displayClientMessage(Component.translatable("msg.zaiagadgets.core_in"), true);
        } else if (held.isEmpty() && !be.core.isEmpty()) {
            ItemHandlerHelper.giveItemToPlayer(pl, be.core);
            be.core = ItemStack.EMPTY;
            be.setChanged();
        } else {
            pl.displayClientMessage(be.core.isEmpty() ? Component.translatable("msg.zaiagadgets.no_core")
                    : Component.translatable("msg.zaiagadgets.gen_status", Charge.percent(be.core), be.buf.e, GConfig.GEN_OUT.get()), true);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void onRemove(BlockState s, Level l, BlockPos p, BlockState n, boolean moved) {
        if (!s.is(n.getBlock()) && l.getBlockEntity(p) instanceof GeneratorBE be && !be.core.isEmpty()) Containers.dropItemStack(l, p.getX(), p.getY(), p.getZ(), be.core);
        super.onRemove(s, l, p, n, moved);
    }
}

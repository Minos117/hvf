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
    public static final net.minecraft.world.level.block.state.properties.IntegerProperty PART = net.minecraft.world.level.block.state.properties.IntegerProperty.create("part", 0, 1);

    public GeneratorBlock() {
        super(Properties.of().mapColor(MapColor.METAL).strength(4f, 8f).sound(SoundType.METAL).noOcclusion());
        registerDefaultState(stateDefinition.any().setValue(FACING, Direction.SOUTH).setValue(PART, 0));
    }

    @Override protected void createBlockStateDefinition(StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> b) { b.add(FACING, PART); }
    @Nullable @Override
    public BlockState getStateForPlacement(BlockPlaceContext c) {
        Direction f = c.getHorizontalDirection().getOpposite();
        BlockPos q = c.getClickedPos().relative(f.getCounterClockWise());
        if (!c.getLevel().isInWorldBounds(q) || !c.getLevel().getBlockState(q).canBeReplaced(c)) return null;
        return defaultBlockState().setValue(FACING, f).setValue(PART, 0);
    }

    @Override
    public void setPlacedBy(Level l, BlockPos p, BlockState s, @Nullable net.minecraft.world.entity.LivingEntity e, ItemStack st) {
        if (!l.isClientSide) l.setBlock(p.relative(s.getValue(FACING).getCounterClockWise()), s.setValue(PART, 1), 3);
    }

    static BlockPos partner(BlockState s, BlockPos p) {
        Direction r = s.getValue(FACING).getCounterClockWise();
        return s.getValue(PART) == 0 ? p.relative(r) : p.relative(r.getOpposite());
    }
    @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }
    @Nullable @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return s.getValue(PART) == 0 ? new GeneratorBE(p, s) : null; }

    @Nullable @Override
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        return t == Reg.GENERATOR_BE.get() ? (lv, p, st, be) -> GeneratorBE.tick(lv, p, st, (GeneratorBE) be) : null;
    }

    @Override
    public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult r) {
        if (l.isClientSide) return InteractionResult.SUCCESS;
        BlockPos lo = s.getValue(PART) == 0 ? p : partner(s, p);
        if (pl instanceof net.minecraft.server.level.ServerPlayer sp && l.getBlockEntity(lo) instanceof GeneratorBE be) {
            net.minecraftforge.network.NetworkHooks.openScreen(sp, new net.minecraft.world.MenuProvider() {
                @Override public Component getDisplayName() { return Component.translatable(getDescriptionId()); }
                @Override public net.minecraft.world.inventory.AbstractContainerMenu createMenu(int id, net.minecraft.world.entity.player.Inventory inv, Player pp) { return new PowerMenu(Reg.GENERATOR_MENU.get(), id, inv, be, be.data()); }
            }, lo);
        }
        return InteractionResult.CONSUME;
    }

    @Override
    public void onRemove(BlockState s, Level l, BlockPos p, BlockState n, boolean moved) {
        if (!s.is(n.getBlock())) {
            if (l.getBlockEntity(p) instanceof GeneratorBE be) Containers.dropContents(l, p, be);
            BlockPos q = partner(s, p);
            BlockState o = l.getBlockState(q);
            if (o.is(this) && o.getValue(PART) != s.getValue(PART)) l.removeBlock(q, false);
        }
        super.onRemove(s, l, p, n, moved);
    }
}

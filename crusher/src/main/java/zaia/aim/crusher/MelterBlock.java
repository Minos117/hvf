package zaia.aim.crusher;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.world.Containers;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraftforge.fluids.FluidUtil;

/** Industrial Cobble Melter: controller block (bottom centre of a 3x3x5 volume) and the 44 invisible part blocks around it. */
public class MelterBlock extends BaseEntityBlock {
    public static final int W = 3, H = 9;
    private static boolean busy, creativeBreak;

    public static final net.minecraft.world.level.block.state.properties.BooleanProperty ITEM_TOP = net.minecraft.world.level.block.state.properties.BooleanProperty.create("item_top"),
            FLUID_DOWN = net.minecraft.world.level.block.state.properties.BooleanProperty.create("fluid_down"),
            FN = net.minecraft.world.level.block.state.properties.BooleanProperty.create("fluid_north"), FE = net.minecraft.world.level.block.state.properties.BooleanProperty.create("fluid_east"),
            FS = net.minecraft.world.level.block.state.properties.BooleanProperty.create("fluid_south"), FW = net.minecraft.world.level.block.state.properties.BooleanProperty.create("fluid_west"),
            EN = net.minecraft.world.level.block.state.properties.BooleanProperty.create("energy_north"), EE = net.minecraft.world.level.block.state.properties.BooleanProperty.create("energy_east"),
            ES = net.minecraft.world.level.block.state.properties.BooleanProperty.create("energy_south"), EW = net.minecraft.world.level.block.state.properties.BooleanProperty.create("energy_west");

    public MelterBlock() {
        super(props());
        registerDefaultState(stateDefinition.any().setValue(ITEM_TOP, false).setValue(FLUID_DOWN, false).setValue(FN, false).setValue(FE, false).setValue(FS, false).setValue(FW, false)
                .setValue(EN, false).setValue(EE, false).setValue(ES, false).setValue(EW, false));
    }
    @Override protected void createBlockStateDefinition(net.minecraft.world.level.block.state.StateDefinition.Builder<net.minecraft.world.level.block.Block, BlockState> b) { b.add(ITEM_TOP, FLUID_DOWN, FN, FE, FS, FW, EN, EE, ES, EW); }

    private static Properties props() {
        return Properties.of().mapColor(MapColor.METAL).strength(4f, 8f).sound(SoundType.METAL).noOcclusion().isViewBlocking((s, g, p) -> false);
    }

    @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new MelterBE(pos, s); }
    @Override public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        return l.isClientSide ? null : createTickerHelper(t, ZaiaCrusher.MELTER_BE.get(), MelterBE::tick);
    }
    @Override public ItemStack getCloneItemStack(BlockGetter g, BlockPos p, BlockState s) { return new ItemStack(ZaiaCrusher.MELTER_ITEM.get()); }

    @Override
    public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult r) { return open(l, p, p, pl, h); }

    static InteractionResult open(Level l, BlockPos ctrl, BlockPos clicked, Player pl, InteractionHand h) {
        if (FluidUtil.interactWithFluidHandler(pl, h, l, ctrl, Direction.NORTH)) return InteractionResult.sidedSuccess(l.isClientSide);
        if (l.isClientSide) return InteractionResult.SUCCESS;
        if (l.getBlockEntity(ctrl) instanceof MelterBE be) pl.openMenu(be);
        return InteractionResult.CONSUME;
    }

    @Override
    public void playerWillDestroy(Level l, BlockPos p, BlockState s, Player pl) { creativeBreak = pl.isCreative(); super.playerWillDestroy(l, p, s, pl); }

    @Override
    public void onRemove(BlockState s, Level l, BlockPos p, BlockState n, boolean moved) {
        if (!s.is(n.getBlock())) dismantle(l, p);
        super.onRemove(s, l, p, n, moved);
    }

    /** removes the whole structure, drops stored items and gives back one Melter item (not in creative) */
    static void dismantle(Level l, BlockPos c) {
        if (busy || l.isClientSide) return;
        busy = true;
        try {
            boolean drop = !creativeBreak;
            creativeBreak = false;
            if (l.getBlockEntity(c) instanceof MelterBE be) be.dropAll(l, c);
            for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) for (int dy = 0; dy < H; dy++) {
                BlockPos q = c.offset(dx, dy, dz);
                if (!q.equals(c) && l.getBlockState(q).is(ZaiaCrusher.MELTER_PART.get())) l.removeBlock(q, false);
            }
            if (l.getBlockState(c).is(ZaiaCrusher.MELTER.get())) l.removeBlock(c, false);
            if (drop) Containers.dropItemStack(l, c.getX() + .5, c.getY() + .5, c.getZ() + .5, new ItemStack(ZaiaCrusher.MELTER_ITEM.get()));
        } finally { busy = false; }
    }

    /** the 44 non-controller blocks; invisible, forward everything to the controller */
    public static class Part extends BaseEntityBlock {
        public Part() { super(props()); }
        @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.INVISIBLE; }
        @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new MelterPartBE(pos, s); }
        @Override public ItemStack getCloneItemStack(BlockGetter g, BlockPos p, BlockState s) { return new ItemStack(ZaiaCrusher.MELTER_ITEM.get()); }

        @Override
        public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult r) {
            if (l.getBlockEntity(p) instanceof MelterPartBE pb && pb.ctrl != null) return MelterBlock.open(l, pb.ctrl, p, pl, h);
            return InteractionResult.PASS;
        }

        @Override
        public void playerWillDestroy(Level l, BlockPos p, BlockState s, Player pl) { creativeBreak = pl.isCreative(); super.playerWillDestroy(l, p, s, pl); }

        @Override
        public void onRemove(BlockState s, Level l, BlockPos p, BlockState n, boolean moved) {
            if (!s.is(n.getBlock()) && l.getBlockEntity(p) instanceof MelterPartBE pb && pb.ctrl != null) dismantle(l, pb.ctrl);
            super.onRemove(s, l, p, n, moved);
        }
    }
}

package zaia.pokeball;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.NbtUtils;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.StateDefinition;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.util.LazyOptional;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** invisible filler of a station. shape 0 = tray floor, 1 = upper pillar, 2 = open air above the plot */
public class StationPart extends BaseEntityBlock {
    public static final IntegerProperty SHAPE = IntegerProperty.create("shape", 0, 2);

    public StationPart() {
        super(StationBlock.props());
        registerDefaultState(stateDefinition.any().setValue(SHAPE, 0).setValue(StationBlock.ROT, 0));
    }
    @Override protected void createBlockStateDefinition(StateDefinition.Builder<Block, BlockState> b) { b.add(SHAPE, StationBlock.ROT); }
    @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.INVISIBLE; }
    @Override public BlockEntity newBlockEntity(BlockPos p, BlockState s) { return new PartBE(p, s); }
    @Override public VoxelShape getShape(BlockState s, BlockGetter g, BlockPos p, CollisionContext c) {
        return switch (s.getValue(SHAPE)) {
            case 0 -> StationBlock.TRAY;
            case 1 -> StationBlock.box(s.getValue(StationBlock.ROT), 0.12, 0, 0.12, 0.68, 0.85, 0.68);
            default -> Shapes.empty();
        };
    }
    @Override public ItemStack getCloneItemStack(BlockGetter g, BlockPos p, BlockState s) {
        return g.getBlockEntity(p) instanceof PartBE pb && pb.ctrl != null ? new ItemStack(g.getBlockState(pb.ctrl).getBlock().asItem()) : ItemStack.EMPTY;
    }
    @Override public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult r) {
        if (l.getBlockEntity(p) instanceof PartBE pb && pb.ctrl != null) return StationBlock.open(l, pb.ctrl, pl);
        return InteractionResult.PASS;
    }
    @Override public void playerWillDestroy(Level l, BlockPos p, BlockState s, Player pl) { StationBlock.creative = pl.isCreative(); super.playerWillDestroy(l, p, s, pl); }
    @Override public void onRemove(BlockState s, Level l, BlockPos p, BlockState n, boolean moved) {
        if (!s.is(n.getBlock()) && l.getBlockEntity(p) instanceof PartBE pb && pb.ctrl != null) {
            BlockState cs = l.getBlockState(pb.ctrl);
            if (cs.getBlock() instanceof StationBlock) StationBlock.dismantle(l, pb.ctrl, cs);
        }
        super.onRemove(s, l, p, n, moved);
    }

    public static class PartBE extends BlockEntity {
        BlockPos ctrl;
        public PartBE(BlockPos p, BlockState s) { super(ZaiaPokeball.PART_BE.get(), p, s); }
        @Override protected void saveAdditional(CompoundTag t) { super.saveAdditional(t); if (ctrl != null) t.put("Ctrl", NbtUtils.writeBlockPos(ctrl)); }
        @Override public void load(CompoundTag t) { super.load(t); ctrl = t.contains("Ctrl") ? NbtUtils.readBlockPos(t.getCompound("Ctrl")) : null; }
        @NotNull @Override public <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
            if (level != null && ctrl != null && level.getBlockEntity(ctrl) instanceof StationBE be) return be.getCapability(cap, side);
            return super.getCapability(cap, side);
        }
    }
}

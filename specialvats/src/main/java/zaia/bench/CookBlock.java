package zaia.bench;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.EntityBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.BlockEntityTicker;
import net.minecraft.world.level.block.entity.BlockEntityType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import net.minecraftforge.network.NetworkHooks;
import org.jetbrains.annotations.Nullable;

/** cooking station: same 2x2x1 layout and storage logic as the workbench, food recipes only. Sneak + empty hand opens the auto-cook menu (fuel + blacklist). */
public class CookBlock extends BenchBlock implements EntityBlock {
    private static final VoxelShape FULL = Shapes.block(), TOP = net.minecraft.world.level.block.Block.box(0, 0, 0, 16, 9, 16);

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return (s.getValue(PART) & 2) != 0 ? TOP : FULL; }

    @Nullable
    @Override
    public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return s.getValue(PART) == 0 ? new CookBE(pos, s) : null; }

    @Nullable
    @Override
    @SuppressWarnings("unchecked")
    public <T extends BlockEntity> BlockEntityTicker<T> getTicker(Level l, BlockState s, BlockEntityType<T> t) {
        if (l.isClientSide || t != Bench.COOK_BE.get()) return null;
        return (lv, p, st, be) -> CookBE.tick(lv, p, st, (CookBE) be);
    }

    @Override
    public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult r) {
        if (!pl.isSecondaryUseActive()) return super.use(s, l, p, pl, h, r);
        if (l.isClientSide) return InteractionResult.SUCCESS;
        if (pl instanceof ServerPlayer sp) openMenu(sp, origin(s, p));
        return InteractionResult.CONSUME;
    }

    static void openMenu(ServerPlayer sp, BlockPos o) {
        if (sp.level().getBlockEntity(o) instanceof CookBE be)
            NetworkHooks.openScreen(sp, new SimpleMenuProvider((id, inv, pp) -> new CookMenu(id, inv, be), Component.translatable("gui.zaiabench.cook.auto")), b -> b.writeBlockPos(o));
    }

    @Override
    public void onRemove(BlockState s, Level l, BlockPos p, BlockState n, boolean moved) {
        if (!s.is(n.getBlock()) && !l.isClientSide && l.getBlockEntity(p) instanceof CookBE be) be.dropContents();
        super.onRemove(s, l, p, n, moved);
    }
}

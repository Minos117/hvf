package zaia.godench;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** Medieval wooden enchanting desk: same screen as the altar, but you pay experience levels. */
public class PoorEnchantedBlock extends Block {
    private static final VoxelShape SHAPE = Shapes.or(box(0, 9.6, 0, 16, 14.25, 16), box(1, 0, 1, 4, 9.6, 4), box(12, 0, 1, 15, 9.6, 4), box(1, 0, 12, 4, 9.6, 15), box(12, 0, 12, 15, 9.6, 15), box(2, 14, 2, 14, 17.5, 14));

    public PoorEnchantedBlock() {
        super(Properties.of().mapColor(MapColor.WOOD).strength(2.5f, 6f).sound(SoundType.WOOD).lightLevel(s -> 5).noOcclusion());
    }

    @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPE; }

    @Override
    public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult r) {
        if (l.isClientSide) return InteractionResult.SUCCESS;
        pl.openMenu(new SimpleMenuProvider((id, inv, player) -> new PoorEnchantedMenu(id, inv, ContainerLevelAccess.create(l, p)),
                Component.translatable("block.godench.poor_enchanted")));
        return InteractionResult.CONSUME;
    }

    @Override
    public void animateTick(BlockState s, Level l, BlockPos p, RandomSource r) {
        if (r.nextInt(4) == 0) l.addParticle(ParticleTypes.ENCHANT, p.getX() + 0.5, p.getY() + 1.1, p.getZ() + 0.5, (r.nextDouble() - 0.5), 0.5, (r.nextDouble() - 0.5));
    }
}

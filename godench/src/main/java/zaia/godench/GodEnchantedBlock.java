package zaia.godench;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.DustParticleOptions;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.RandomSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.BaseEntityBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.SoundType;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;
import org.joml.Vector3f;

public class GodEnchantedBlock extends BaseEntityBlock {
    private static final VoxelShape SHAPE = Shapes.or(
            box(0, 0, 0, 16, 11, 16), box(3, 11, 3, 13, 16, 13),
            box(0, 11, 0, 3.5, 20, 3.5), box(12.5, 11, 0, 16, 20, 3.5), box(0, 11, 12.5, 3.5, 20, 16), box(12.5, 11, 12.5, 16, 20, 16));
    private static final DustParticleOptions PURPLE = new DustParticleOptions(new Vector3f(0.72f, 0.3f, 1f), 1.0f);

    public GodEnchantedBlock() {
        super(Properties.of().mapColor(MapColor.COLOR_PURPLE).strength(8f, 1200f).requiresCorrectToolForDrops()
                .sound(SoundType.NETHERITE_BLOCK).lightLevel(s -> 13).noOcclusion());
    }

    @Override public RenderShape getRenderShape(BlockState s) { return RenderShape.MODEL; }
    @Override public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return SHAPE; }
    @Override public BlockEntity newBlockEntity(BlockPos pos, BlockState s) { return new GodEnchantedBE(pos, s); }

    @Override
    public InteractionResult use(BlockState s, Level l, BlockPos p, Player pl, InteractionHand h, BlockHitResult r) {
        if (l.isClientSide) return InteractionResult.SUCCESS;
        pl.openMenu(new SimpleMenuProvider((id, inv, player) -> new GodEnchantedMenu(id, inv, ContainerLevelAccess.create(l, p)),
                Component.translatable("block.godench.god_enchanted")));
        return InteractionResult.CONSUME;
    }

    /** purple dust rising from the pedestal and enchant glyphs streaming in, like an enchanting table with bookshelves */
    @Override
    public void animateTick(BlockState s, Level l, BlockPos p, RandomSource r) {
        for (int i = 0; i < 2; i++) {
            double a = r.nextDouble() * Math.PI * 2, rad = 0.9 + r.nextDouble() * 0.4;
            l.addParticle(ParticleTypes.ENCHANT, p.getX() + 0.5, p.getY() + 1.9, p.getZ() + 0.5,
                    Math.cos(a) * rad, -1.2 - r.nextDouble() * 0.6, Math.sin(a) * rad);
        }
        if (r.nextInt(2) == 0) {
            l.addParticle(PURPLE, p.getX() + 0.35 + r.nextDouble() * 0.3, p.getY() + 1.1, p.getZ() + 0.35 + r.nextDouble() * 0.3,
                    0, 0.04 + r.nextDouble() * 0.03, 0);
        }
        if (r.nextInt(12) == 0) {
            l.addParticle(ParticleTypes.PORTAL, p.getX() + 0.5, p.getY() + 1.3, p.getZ() + 0.5, (r.nextDouble() - 0.5), 0.3, (r.nextDouble() - 0.5));
        }
    }
}

package zaia.bench;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockBehaviour;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.material.MapColor;

/** Growth Accelerator: every second gives extra random ticks to crops, stems, saplings, nether wart, berries and cocoa around it. Tier I/II/III = bigger area and more ticks. */
public class GrowthBlock extends Block {
    static final int[] RADIUS = {3, 5, 8};
    static final int[] ROLLS = {1, 2, 4};
    private final int tier;

    public GrowthBlock(int tier) {
        super(BlockBehaviour.Properties.of().mapColor(MapColor.METAL).strength(2.5f, 6f).sound(SoundType.METAL).lightLevel(s -> 6));
        this.tier = tier;
    }

    @Override public void onPlace(BlockState s, Level l, BlockPos p, BlockState old, boolean moved) {
        if (!l.isClientSide) l.scheduleTick(p, this, 20);
    }

    private static boolean growable(Block b) {
        return b instanceof CropBlock || b instanceof StemBlock || b instanceof SaplingBlock || b instanceof NetherWartBlock
                || b instanceof SweetBerryBushBlock || b instanceof CocoaBlock || b instanceof BambooSaplingBlock || b instanceof CactusBlock
                || b instanceof SugarCaneBlock;
    }

    @Override public void tick(BlockState s, ServerLevel l, BlockPos p, RandomSource r) {
        int rad = RADIUS[tier], rolls = ROLLS[tier];
        BlockPos.MutableBlockPos q = new BlockPos.MutableBlockPos();
        for (int x = -rad; x <= rad; x++) for (int z = -rad; z <= rad; z++) for (int y = -2; y <= 3; y++) {
            q.set(p.getX() + x, p.getY() + y, p.getZ() + z);
            if (!l.isLoaded(q)) continue;
            BlockState b = l.getBlockState(q);
            if (!growable(b.getBlock())) continue;
            for (int i = 0; i < rolls; i++) {
                b = l.getBlockState(q);
                if (!growable(b.getBlock())) break;
                b.randomTick(l, q.immutable(), r);
            }
        }
        l.scheduleTick(p, this, 20);
    }
}

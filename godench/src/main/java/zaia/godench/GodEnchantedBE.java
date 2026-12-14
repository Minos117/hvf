package zaia.godench;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

/** No stored data: it only exists so the animated renderer can draw the floating books, runes and beam. */
public class GodEnchantedBE extends BlockEntity {
    public GodEnchantedBE(BlockPos pos, BlockState state) { super(GodEnchanted.ALTAR_BE.get(), pos, state); }

    @Override
    public AABB getRenderBoundingBox() {
        return new AABB(worldPosition).inflate(2.0, 0.0, 2.0).expandTowards(0, 5, 0);
    }
}

package zaia.bench;

import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.CollisionContext;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

/** cooking station: same 2x2x1 layout and storage logic as the workbench, food recipes only */
public class CookBlock extends BenchBlock {
    private static final VoxelShape FULL = Shapes.block(), TOP = net.minecraft.world.level.block.Block.box(0, 0, 0, 16, 9, 16);

    @Override
    public VoxelShape getShape(BlockState s, BlockGetter l, BlockPos p, CollisionContext c) { return (s.getValue(PART) & 2) != 0 ? TOP : FULL; }
}

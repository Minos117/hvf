package zaia.cotton;

import net.minecraft.world.level.ItemLike;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.state.BlockBehaviour;

public class CottonCropBlock extends CropBlock {
    public CottonCropBlock() { super(BlockBehaviour.Properties.copy(Blocks.WHEAT)); }
    @Override protected ItemLike getBaseSeedId() { return ZaiaCotton.SEEDS.get(); }
}

package zaia.aim.crusher;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.context.UseOnContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;

/** Right click a pipe side to cycle it (extractor: pull / deliver / off; plain pipe: on / off). Sneak + right click picks the pipe up. */
public class ZWrenchItem extends Item {
    public ZWrenchItem() { super(new Item.Properties().stacksTo(1)); }

    @Override
    public InteractionResult onItemUseFirst(ItemStack stack, UseOnContext c) {
        Level l = c.getLevel();
        BlockPos pos = c.getClickedPos();
        BlockState s = l.getBlockState(pos);
        boolean fluid = s.getBlock() instanceof ZLine;
        if (!(s.getBlock() instanceof ZPipeBlock) && !fluid) return InteractionResult.PASS;
        if (l.isClientSide) return InteractionResult.SUCCESS;
        if (c.getPlayer() != null && c.getPlayer().isShiftKeyDown()) {
            l.destroyBlock(pos, true, c.getPlayer());
            return InteractionResult.CONSUME;
        }
        Vec3 v = c.getClickLocation().subtract(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5);
        double ax = Math.abs(v.x), ay = Math.abs(v.y), az = Math.abs(v.z), m = Math.max(ax, Math.max(ay, az));
        Direction d = c.getClickedFace();
        if (m > 0.26) d = m == ax ? (v.x > 0 ? Direction.EAST : Direction.WEST) : m == ay ? (v.y > 0 ? Direction.UP : Direction.DOWN) : (v.z > 0 ? Direction.SOUTH : Direction.NORTH);
        BlockState n;
        if (s.getBlock() instanceof ZFluidValveBlock valve) n = valve.toggle(s);
        else if (s.getBlock() instanceof ZFluidPipeBlock fp) {
            var fax = s.getValue(ZFluidPipeBlock.AXIS);
            double along = fax == net.minecraft.core.Direction.Axis.X ? v.x : fax == net.minecraft.core.Direction.Axis.Y ? v.y : v.z;
            n = fp.cycle(s, l, pos, net.minecraft.core.Direction.fromAxisAndDirection(fax, along >= 0 ? net.minecraft.core.Direction.AxisDirection.POSITIVE : net.minecraft.core.Direction.AxisDirection.NEGATIVE));
        }
        else n = ((ZPipeBlock) s.getBlock()).cycle(s, l, pos, d);
        if (n != s) {
            l.setBlock(pos, n, 3);
            l.playSound(null, pos, SoundEvents.UI_BUTTON_CLICK.value(), SoundSource.BLOCKS, 0.6f, 1.4f);
        }
        return InteractionResult.CONSUME;
    }
}

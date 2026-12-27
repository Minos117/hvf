package zaia.survival;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ArmorMaterials;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.AbstractFurnaceBlock;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CampfireBlock;
import net.minecraft.world.level.block.state.BlockState;

/** the temperature around a player (degrees C) and how well their armour keeps the cold out */
final class Climate {
    private Climate() { }

    static float ambient(ServerPlayer p) {
        Level l = p.level();
        BlockPos pos = p.blockPosition();
        float base;
        if (l.dimension() == Level.NETHER) base = 45f;
        else if (l.dimension() == Level.END) base = 8f;
        else {
            float bt = l.getBiome(pos).value().getBaseTemperature(); // plains 0.8, desert 2.0, snowy below 0
            base = 10f + bt * 17.5f;
            long dt = l.getDayTime() % 24000;
            if (dt >= 13000 && dt < 23000) base -= bt > 1.5f ? 14f : 6f;     // night, deserts swing the most
            if (!l.canSeeSky(pos)) base = pos.getY() < 55 ? base * 0.3f + 12f * 0.7f : base * 0.5f + 20f * 0.5f; // caves stay mild, a roof gives shade
            if (l.isRainingAt(pos)) base -= l.isThundering() ? 6f : 4f;
            if (pos.getY() > 90) base -= (pos.getY() - 90) * 0.08f;
            if (p.isInPowderSnow) base -= 5f;
        }
        if (p.isInWaterOrBubble()) base -= 7f;
        float total = base + heat(l, pos, base < 18f, l.dimension() == Level.NETHER);
        if (p.hasEffect(net.minecraft.world.effect.MobEffects.FIRE_RESISTANCE)) total = Math.min(total, 28f);
        return Math.min(total, 46f);
    }

    /** warmth from lava, fire, campfires, lit furnaces and torches within 4 blocks */
    private static float heat(Level l, BlockPos c, boolean cold, boolean nether) {
        float sum = 0;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -4; dx <= 4; dx++) for (int dz = -4; dz <= 4; dz++) for (int dy = -2; dy <= 3; dy++) {
            BlockState s = l.getBlockState(m.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz));
            if (s.isAir()) continue;
            float w = 0;
            if (s.getFluidState().is(FluidTags.LAVA)) w = 22;
            else if (s.is(Blocks.FIRE)) w = 10;
            else if (s.is(Blocks.SOUL_FIRE)) w = 8;
            else if (s.getBlock() instanceof CampfireBlock && s.getValue(CampfireBlock.LIT)) w = 14;
            else if (cold && s.getBlock() instanceof AbstractFurnaceBlock && s.getValue(AbstractFurnaceBlock.LIT)) w = 8;
            else if (s.is(Blocks.MAGMA_BLOCK)) w = 6;
            else if (cold && (s.is(Blocks.TORCH) || s.is(Blocks.WALL_TORCH) || s.is(Blocks.LANTERN))) w = 2.5f;
            if (w == 0) continue;
            double d = Math.sqrt(dx * dx + dy * dy + dz * dz);
            sum += w * (float) Math.max(0, 1 - d / 5.0);
        }
        return Math.min(nether ? 3f : 30f, sum);
    }

    /** 0..1+ : leather keeps most warmth, other armour a little */
    static float insulation(ServerPlayer p) {
        float ins = 0;
        for (EquipmentSlot slot : new EquipmentSlot[]{EquipmentSlot.HEAD, EquipmentSlot.CHEST, EquipmentSlot.LEGS, EquipmentSlot.FEET}) {
            ItemStack s = p.getItemBySlot(slot);
            if (s.isEmpty()) continue;
            ins += s.getItem() instanceof ArmorItem a && a.getMaterial() == ArmorMaterials.LEATHER ? 0.25f : 0.1f;
        }
        return ins;
    }
}

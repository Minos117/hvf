package zaia.gadgets;

import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.fml.DistExecutor;

/** iDroid: handheld location scanner. Right click opens the scanner screen. */
public class IdroidItem extends Item {
    public IdroidItem() { super(new Item.Properties().stacksTo(1)); }

    @Override
    public InteractionResultHolder<ItemStack> use(Level level, Player p, InteractionHand h) {
        if (level.isClientSide) DistExecutor.unsafeRunWhenOn(Dist.CLIENT, () -> IdroidClient::open);
        return InteractionResultHolder.sidedSuccess(p.getItemInHand(h), level.isClientSide);
    }
}

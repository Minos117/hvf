package zaia.gadgets;

import net.minecraft.network.chat.Component;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Rarity;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.level.Level;
import org.jetbrains.annotations.Nullable;

import java.util.List;

public class FusionCoreItem extends Item {
    public FusionCoreItem() { super(new Item.Properties().stacksTo(1).rarity(Rarity.RARE)); }

    @Override public boolean isBarVisible(ItemStack s) { return true; }
    @Override public int getBarWidth(ItemStack s) { return Math.round(13f * Charge.get(s) / Math.max(1, Charge.cap(s))); }
    @Override public int getBarColor(ItemStack s) { return Charge.get(s) <= 0 ? 0x884444 : 0x66FF88; }

    // ---- hold right click for a while, let go to throw it as a bomb ----
    @Override public int getUseDuration(ItemStack s) { return 72000; }
    @Override public net.minecraft.world.item.UseAnim getUseAnimation(ItemStack s) { return net.minecraft.world.item.UseAnim.SPEAR; }

    @Override
    public net.minecraft.world.InteractionResultHolder<ItemStack> use(Level l, net.minecraft.world.entity.player.Player p, net.minecraft.world.InteractionHand h) {
        p.startUsingItem(h);
        return net.minecraft.world.InteractionResultHolder.consume(p.getItemInHand(h));
    }

    @Override
    public void onUseTick(Level l, net.minecraft.world.entity.LivingEntity e, ItemStack s, int left) {
        int held = getUseDuration(s) - left, need = GConfig.BOMB_HOLD.get();
        if (l.isClientSide) return;
        if (held < need && held % 20 == 0)
            l.playSound(null, e.getX(), e.getY(), e.getZ(), net.minecraft.sounds.SoundEvents.NOTE_BLOCK_HAT.value(), net.minecraft.sounds.SoundSource.PLAYERS, 0.6f, 0.8f + held / (float) need);
        if (held == need) {
            l.playSound(null, e.getX(), e.getY(), e.getZ(), net.minecraft.sounds.SoundEvents.NOTE_BLOCK_PLING.value(), net.minecraft.sounds.SoundSource.PLAYERS, 1f, 2f);
            if (e instanceof net.minecraft.world.entity.player.Player p) p.displayClientMessage(Component.translatable("msg.zaiagadgets.bomb_armed"), true);
        }
    }

    @Override
    public void releaseUsing(ItemStack s, Level l, net.minecraft.world.entity.LivingEntity e, int left) {
        if (getUseDuration(s) - left < GConfig.BOMB_HOLD.get() || l.isClientSide) return;
        FusionBomb b = new FusionBomb(l, e);
        b.setItem(s.copyWithCount(1));
        b.shootFromRotation(e, e.getXRot(), e.getYRot(), 0f, 1.1f, 1f);
        l.addFreshEntity(b);
        l.playSound(null, e.getX(), e.getY(), e.getZ(), net.minecraft.sounds.SoundEvents.SNOWBALL_THROW, net.minecraft.sounds.SoundSource.PLAYERS, 1f, 0.5f);
        if (!(e instanceof net.minecraft.world.entity.player.Player p && p.getAbilities().instabuild)) s.shrink(1);
    }

    @Override
    public void appendHoverText(ItemStack s, @Nullable Level l, List<Component> tip, TooltipFlag f) {
        tip.add(Component.translatable("tip.zaiagadgets.charge", Charge.get(s), Charge.cap(s)));
        tip.add(Component.translatable("tip.zaiagadgets.maxcap", 100L * Charge.cap(s) / GConfig.CORE_CAP.get()));
        tip.add(Component.translatable("tip.zaiagadgets.bomb", GConfig.BOMB_HOLD.get() / 20, GConfig.BOMB_FUSE.get() / 20).withStyle(net.minecraft.ChatFormatting.RED));
    }
}

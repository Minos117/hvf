package zaia.survival;

import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResultHolder;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.ItemUtils;
import net.minecraft.world.item.UseAnim;
import net.minecraft.world.level.Level;

/** a crafted medicine: bandage, cold medicine, charcoal tablet, antibiotic, painkiller, rehydration salts */
public class Med extends Item {
    private final String kind;

    public Med(String kind) {
        super(new Item.Properties().stacksTo(16));
        this.kind = kind;
    }

    @Override public int getUseDuration(ItemStack s) { return 24; }

    @Override public UseAnim getUseAnimation(ItemStack s) { return kind.equals("rehydration_salts") ? UseAnim.DRINK : UseAnim.EAT; }

    @Override public InteractionResultHolder<ItemStack> use(Level l, Player p, InteractionHand h) { return ItemUtils.startUsingInstantly(l, p, h); }

    @Override
    public ItemStack finishUsingItem(ItemStack s, Level l, LivingEntity e) {
        if (!l.isClientSide && e instanceof ServerPlayer p) {
            boolean ok = switch (kind) {
                case "bandage" -> Illness.cure(p, Illness.WOUND);
                case "cold_medicine" -> Illness.cure(p, Illness.COLD);
                case "charcoal_tablet" -> Illness.cure(p, Illness.POISON);
                case "antibiotic" -> { boolean a = Illness.cure(p, Illness.INFECTION); boolean b = Illness.cure(p, Illness.WOUND); yield a || b; }
                case "painkiller" -> Illness.cure(p, Illness.PAIN);
                case "decompression_tablet" -> Illness.cure(p, Illness.BENDS);
                case "rehydration_salts" -> { Illness.cure(p, Illness.HEAT); Body.addThirst(p, 30f); yield true; }
                default -> false;
            };
            if (!ok) {
                p.displayClientMessage(Component.literal("Nothing to treat with this"), true);
                return s;
            }
            p.displayClientMessage(Component.literal("Treated"), true);
            if (!p.getAbilities().instabuild) s.shrink(1);
        }
        return s;
    }
}

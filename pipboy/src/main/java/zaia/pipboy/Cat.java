package zaia.pipboy;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.*;
import net.minecraftforge.registries.ForgeRegistries;

/** Inventory categories of the list view. */
enum Cat {
    ALL, WEAPONS, APPAREL, AID, AMMO, MISC;

    private static boolean tacz(ItemStack s, String part) {
        ResourceLocation k = ForgeRegistries.ITEMS.getKey(s.getItem());
        return k != null && k.getNamespace().equals("tacz") && k.getPath().contains(part);
    }

    private static boolean weapon(ItemStack s) {
        Item i = s.getItem();
        return i instanceof SwordItem || i instanceof DiggerItem || i instanceof HoeItem || i instanceof ShearsItem || i instanceof FlintAndSteelItem || i instanceof FishingRodItem || i instanceof BowItem || i instanceof CrossbowItem || i instanceof TridentItem || tacz(s, "kinetic_gun");
    }

    private static boolean apparel(ItemStack s) { return s.getItem() instanceof ArmorItem || s.getItem() instanceof ShieldItem; }

    private static boolean aid(ItemStack s) { return s.isEdible() || s.getItem() instanceof PotionItem; }

    private static boolean ammo(ItemStack s) { return s.getItem() instanceof ArrowItem || tacz(s, "ammo"); }

    boolean match(ItemStack s) {
        return switch (this) {
            case ALL -> true;
            case WEAPONS -> weapon(s);
            case APPAREL -> apparel(s);
            case AID -> aid(s);
            case AMMO -> ammo(s);
            case MISC -> !weapon(s) && !apparel(s) && !aid(s) && !ammo(s);
        };
    }
}

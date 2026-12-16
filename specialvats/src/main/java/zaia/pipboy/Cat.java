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
        return i instanceof SwordItem || i instanceof TieredItem || toolish(s) || i instanceof DiggerItem || i instanceof HoeItem || i instanceof ShearsItem || i instanceof FlintAndSteelItem || i instanceof FishingRodItem || i instanceof BowItem || i instanceof CrossbowItem || i instanceof TridentItem || tacz(s, "kinetic_gun");
    }

    /** modded tools: forge tools tag, or a tool-like id (hammer, wrench, paxel, ...) */
    private static boolean toolish(ItemStack s) {
        if (s.is(net.minecraft.tags.ItemTags.TOOLS)) return true;
        if (s.is(net.minecraft.tags.ItemTags.create(new ResourceLocation("forge", "tools")))) return true;
        ResourceLocation k = ForgeRegistries.ITEMS.getKey(s.getItem());
        if (k == null) return false;
        String p = k.getPath();
        for (String w : new String[]{"pickaxe", "axe", "shovel", "hoe", "hammer", "wrench", "paxel", "sickle", "crowbar", "saw", "sword", "knife", "dagger", "spear"}) if (p.endsWith(w) || p.contains(w + "_") || p.contains("_" + w)) return true;
        return false;
    }

    private static boolean apparel(ItemStack s) { return s.getItem() instanceof ArmorItem || s.getItem() instanceof ShieldItem; }

    private static boolean aid(ItemStack s) { return s.isEdible() || s.getItem() instanceof PotionItem || s.is(PipBoy.SUPER_STIMPAK.get()); }

    private static boolean ammo(ItemStack s) { return s.getItem() instanceof ArrowItem || tacz(s, "ammo"); }

    /** sort key: weapons, apparel, aid, ammo, then everything else */
    static int group(ItemStack s) { return weapon(s) ? 0 : apparel(s) ? 1 : aid(s) ? 2 : ammo(s) ? 3 : 4; }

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

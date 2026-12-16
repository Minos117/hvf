package zaia.godench;

import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.ContainerLevelAccess;

public class PoorEnchantedMenu extends GodEnchantedMenu {
    public PoorEnchantedMenu(int id, Inventory inv) { this(id, inv, ContainerLevelAccess.NULL); }

    public PoorEnchantedMenu(int id, Inventory inv, ContainerLevelAccess access) { super(GodEnchanted.POOR_MENU.get(), true, id, inv, access); }
}

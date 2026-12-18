package zaia.lock;

import net.minecraft.world.item.Item;

/** right-click a chest, barrel or shulker box with it to lock it */
public class LockItem extends Item {
    public final int level;
    public LockItem(int level) { super(new Item.Properties()); this.level = level; }
}

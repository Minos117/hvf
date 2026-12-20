package zaia.pokeball;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.inventory.SimpleContainerData;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.network.NetworkHooks;

/** pet panel: stats, follow / stay / back into the ball, and a slot to feed upgrades */
public class AllyMenu extends AbstractContainerMenu {
    public static final int B_FOLLOW = 0, B_STAY = 1, B_RECALL = 2, B_FEED = 3, B_FEED_ALL = 4;
    final Mob mob;
    final ContainerData data;
    final SimpleContainer feed = new SimpleContainer(1);
    final net.minecraft.world.Container gunBox;
    final net.minecraft.world.Container ammo;

    static void open(ServerPlayer p, Mob m) {
        NetworkHooks.openScreen(p, new SimpleMenuProvider((id, inv, pl) -> new AllyMenu(id, inv, m, server(m)), m.getName()), b -> b.writeVarInt(m.getId()));
    }

    static ContainerData server(Mob m) {
        return new ContainerData() {
            @Override public int get(int i) {
                CompoundTag t = m.getPersistentData();
                var dmg = m.getAttribute(Attributes.ATTACK_DAMAGE);
                var spd = m.getAttribute(Attributes.MOVEMENT_SPEED);
                return switch (i) {
                    case 0 -> (int) Math.ceil(m.getHealth());
                    case 1 -> (int) Math.ceil(m.getMaxHealth());
                    case 2 -> dmg == null ? -1 : (int) Math.round(dmg.getValue() * 10);
                    case 3 -> spd == null ? 0 : (int) Math.round(spd.getValue() * 1000);
                    case 4 -> (t.contains(Ally.LIFE) ? t.getInt(Ally.LIFE) : Ally.START_LIFE) / 20;
                    case 5 -> Ally.level(t);
                    case 6 -> t.getInt(Ally.MODE);
                    case 7 -> t.getInt(Ally.HP);
                    case 8 -> t.getInt(Ally.DMG);
                    default -> t.getInt(Ally.SPD);
                };
            }
            @Override public void set(int i, int v) { }
            @Override public int getCount() { return 10; }
        };
    }

    public static AllyMenu client(int id, Inventory inv, FriendlyByteBuf b) {
        Entity e = inv.player.level().getEntity(b.readVarInt());
        return new AllyMenu(id, inv, e instanceof Mob m ? m : null, new SimpleContainerData(10));
    }

    public AllyMenu(int id, Inventory inv, Mob mob, ContainerData data) {
        super(ZaiaPokeball.ALLY_MENU.get(), id);
        this.mob = mob; this.data = data;
        boolean server = mob != null && !inv.player.level().isClientSide;
        gunBox = server ? new HandBox(mob) : new SimpleContainer(1);
        ammo = server ? Guns.bag(mob) : new SimpleContainer(Guns.AMMO_SLOTS);
        addSlot(new Slot(feed, 0, 8, 114));
        addSlot(new Slot(gunBox, 0, 8, 138) {
            @Override public boolean mayPlace(ItemStack s) { return Weapons.isWeapon(s); }
            @Override public int getMaxStackSize() { return 1; }
        });
        for (int i = 0; i < Guns.AMMO_SLOTS; i++) addSlot(new Slot(ammo, i, 84 + i * 18, 138) { @Override public boolean mayPlace(ItemStack s) { return Guns.isAnyAmmo(s) || Weapons.isArrow(s); } });
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, 8 + c * 18, 172 + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, 230));
        addDataSlots(data);
    }

    @Override public boolean clickMenuButton(Player p, int id) {
        if (mob == null || !mob.isAlive()) return false;
        switch (id) {
            case B_FOLLOW -> Ally.setMode(mob, 0);
            case B_STAY -> Ally.setMode(mob, 1);
            case B_RECALL -> {
                ItemStack ball = Ally.ballOf(mob);
                mob.discard();
                net.minecraftforge.items.ItemHandlerHelper.giveItemToPlayer(p, ball);
                p.closeContainer();
            }
            case B_FEED, B_FEED_ALL -> {
                ItemStack s = feed.getItem(0);
                int guard = 64;
                while (!s.isEmpty() && guard-- > 0) {
                    if (Ally.feed(p, mob, s) != 1) break;
                    if (p.getAbilities().instabuild) s.shrink(1);
                    if (id == B_FEED) break;
                }
                feed.setChanged();
            }
            default -> { return false; }
        }
        return true;
    }

    @Override public void removed(Player p) { super.removed(p); clearContainer(p, feed); }

    @Override public ItemStack quickMoveStack(Player pl, int index) {
        Slot slot = slots.get(index);
        if (slot == null || !slot.hasItem()) return ItemStack.EMPTY;
        ItemStack st = slot.getItem(), copy = st.copy();
        int mine = 2 + Guns.AMMO_SLOTS;
        if (index < mine) { if (!moveItemStackTo(st, mine, slots.size(), true)) return ItemStack.EMPTY; }
        else if (Weapons.isWeapon(st) && !slots.get(1).hasItem()) { if (!moveItemStackTo(st, 1, 2, false)) return ItemStack.EMPTY; }
        else if (Guns.isAnyAmmo(st) || Weapons.isArrow(st)) { if (!moveItemStackTo(st, 2, mine, false)) return ItemStack.EMPTY; }
        else if (!moveItemStackTo(st, 0, 1, false)) return ItemStack.EMPTY;
        if (st.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        return copy;
    }

    /** the mob's main hand seen as a one-slot container */
    static class HandBox implements net.minecraft.world.Container {
        final Mob m;
        HandBox(Mob m) { this.m = m; }
        @Override public int getContainerSize() { return 1; }
        @Override public boolean isEmpty() { return m.getMainHandItem().isEmpty(); }
        @Override public ItemStack getItem(int i) { return m.getMainHandItem(); }
        @Override public ItemStack removeItem(int i, int n) { ItemStack s = m.getMainHandItem().split(n); if (m.getMainHandItem().isEmpty()) Guns.equip(m, ItemStack.EMPTY); return s; }
        @Override public ItemStack removeItemNoUpdate(int i) { ItemStack s = m.getMainHandItem(); Guns.equip(m, ItemStack.EMPTY); return s; }
        @Override public void setItem(int i, ItemStack s) { Guns.equip(m, s); }
        @Override public void setChanged() { }
        @Override public boolean stillValid(Player p) { return m.isAlive(); }
        @Override public void clearContent() { Guns.equip(m, ItemStack.EMPTY); }
    }

    @Override public boolean stillValid(Player p) { return mob == null || (mob.isAlive() && !mob.isRemoved() && p.distanceToSqr(mob) < 16 * 16); }
}

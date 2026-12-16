package zaia.godench;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.util.Mth;
import net.minecraft.world.Container;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerLevelAccess;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** One item slot (14,28) plus the player inventory. All enchanting is done by {@link #apply}, checked on the server. */
public class GodEnchantedMenu extends AbstractContainerMenu {
    public static final int INV_X = 59, INV_Y = 186, HOT_Y = 244;
    final Container box = new SimpleContainer(1);
    private final ContainerLevelAccess access;
    /** the cheaper Poor Enchant table: XP cost, vanilla maximum levels, no treasure enchantments, no conflicts */
    public final boolean poor;

    public GodEnchantedMenu(int id, Inventory inv) { this(id, inv, ContainerLevelAccess.NULL); }

    public GodEnchantedMenu(int id, Inventory inv, ContainerLevelAccess access) {
        this(GodEnchanted.ALTAR_MENU.get(), false, id, inv, access);
    }

    protected GodEnchantedMenu(net.minecraft.world.inventory.MenuType<?> type, boolean poor, int id, Inventory inv, ContainerLevelAccess access) {
        super(type, id);
        this.poor = poor;
        this.access = access;
        addSlot(new Slot(box, 0, 14, 28) {
            @Override public boolean mayPlace(ItemStack s) { return EnchantStore.canHold(s); }
            @Override public int getMaxStackSize() { return 1; }
        });
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c + r * 9 + 9, INV_X + c * 18, INV_Y + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, INV_X + c * 18, HOT_Y));
    }

    public ItemStack item() { return box.getItem(0); }

    /** highest level this table can give for the enchantment */
    public int maxFor(Enchantment e) { return poor ? e.getMaxLevel() : Math.min(GodConfig.MAX_LEVEL.get(), EnchantStore.HARD_MAX); }

    public boolean offers(Enchantment e, boolean alreadyHas) { return !poor || alreadyHas || !e.isTreasureOnly(); }

    /** XP levels needed for the change cur -> want */
    public static int cost(Map<Enchantment, Integer> cur, Map<Enchantment, Integer> want) {
        int n = 0;
        for (Map.Entry<Enchantment, Integer> en : want.entrySet()) n += Math.max(0, en.getValue() - cur.getOrDefault(en.getKey(), 0));
        return n * GodConfig.POOR_XP_PER_LEVEL.get();
    }

    /** server side: validates every request, then writes the enchantments onto the item */
    public void apply(ServerPlayer p, String[] ids, int[] levels) {
        ItemStack st = box.getItem(0);
        if (st.isEmpty() || ids.length != levels.length) return;
        Map<Enchantment, Integer> cur = EnchantStore.get(st), want = new LinkedHashMap<>(cur);
        List<Enchantment> allowed = EnchantStore.compatible(st);
        for (int i = 0; i < ids.length; i++) {
            ResourceLocation rl = ResourceLocation.tryParse(ids[i]);
            Enchantment e = rl == null ? null : ForgeRegistries.ENCHANTMENTS.getValue(rl);
            if (e == null || !allowed.contains(e) || !offers(e, cur.containsKey(e))) continue;
            int lvl = Mth.clamp(levels[i], 0, Math.max(maxFor(e), cur.getOrDefault(e, 0)));
            if (lvl <= 0) want.remove(e); else want.put(e, lvl);
        }
        if (want.equals(cur)) return;
        if (poor || !GodConfig.ALLOW_CONFLICTS.get()) {
            List<Enchantment> keys = new ArrayList<>(want.keySet());
            for (int a = 0; a < keys.size(); a++) for (int b = a + 1; b < keys.size(); b++) {
                if (!keys.get(a).isCompatibleWith(keys.get(b))) {
                    p.displayClientMessage(Component.literal("These enchantments cannot be combined: ").append(Component.translatable(keys.get(a).getDescriptionId()))
                            .append(" + ").append(Component.translatable(keys.get(b).getDescriptionId())), true);
                    return;
                }
            }
        }
        int cost = poor ? cost(cur, want) : 0;
        if (cost > 0 && !p.getAbilities().instabuild) {
            if (p.experienceLevel < cost) { p.displayClientMessage(Component.translatable("gui.godench.needxp", cost), true); return; }
            p.giveExperienceLevels(-cost);
        }
        box.setItem(0, EnchantStore.set(st, want));
        broadcastChanges();
        access.execute((level, pos) -> {
            level.playSound(null, pos, SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.BLOCKS, 1f, 0.8f);
            level.playSound(null, pos, SoundEvents.PLAYER_LEVELUP, SoundSource.BLOCKS, 0.6f, 1.4f);
            if (level instanceof ServerLevel sl) {
                sl.sendParticles(ParticleTypes.ENCHANT, pos.getX() + 0.5, pos.getY() + 1.4, pos.getZ() + 0.5, 60, 0.6, 0.6, 0.6, 0.6);
                sl.sendParticles(ParticleTypes.WITCH, pos.getX() + 0.5, pos.getY() + 1.2, pos.getZ() + 0.5, 25, 0.4, 0.5, 0.4, 0.05);
            }
        });
    }

    @Override
    public ItemStack quickMoveStack(Player pl, int index) {
        Slot slot = slots.get(index);
        if (slot == null || !slot.hasItem()) return ItemStack.EMPTY;
        ItemStack st = slot.getItem(), copy = st.copy();
        if (index == 0) {
            if (!moveItemStackTo(st, 1, slots.size(), true)) return ItemStack.EMPTY;
        } else if (!moveItemStackTo(st, 0, 1, false)) return ItemStack.EMPTY;
        if (st.isEmpty()) slot.set(ItemStack.EMPTY); else slot.setChanged();
        if (st.getCount() == copy.getCount()) return ItemStack.EMPTY;
        slot.onTake(pl, st);
        return copy;
    }

    @Override
    public void removed(Player p) {
        super.removed(p);
        if (!p.level().isClientSide) clearContainer(p, box);
    }

    @Override public boolean stillValid(Player p) { return stillValid(access, p, poor ? GodEnchanted.POOR_ALTAR.get() : GodEnchanted.ALTAR.get()); }
}

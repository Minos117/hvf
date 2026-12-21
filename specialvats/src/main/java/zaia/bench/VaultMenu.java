package zaia.bench;

import net.minecraft.network.protocol.game.ClientboundContainerSetSlotPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.core.BlockPos;

/** Only the player's inventory are real slots; the 54 vault cells are synced by our own packets (counts go far past 127). */
public class VaultMenu extends AbstractContainerMenu {
    final VaultBE be;
    /** the vault being shown: the block's, or the player's stash; null on the client */
    final Vault vault;
    private int lastVer = -1;
    private ServerPlayer lastPlayer;
    /** client copy of the vault */
    public final ItemStack[] keys = new ItemStack[Vault.SLOTS];
    public final int[] counts = new int[Vault.SLOTS];

    public VaultMenu(int id, Inventory inv, BlockPos pos) {
        this(id, inv, inv.player.level().getBlockEntity(pos) instanceof VaultBE v ? v : null);
    }

    /** server: the player's own Pip-Boy stash */
    public VaultMenu(int id, Inventory inv, Vault stash) { this(id, inv, null, stash); }

    public VaultMenu(int id, Inventory inv, VaultBE be) { this(id, inv, be, be == null ? null : be.vault); }

    private VaultMenu(int id, Inventory inv, VaultBE be, Vault vault) {
        super(Bench.VAULT_MENU.get(), id);
        this.be = be;
        this.vault = vault;
        if (inv.player instanceof ServerPlayer sp) lastPlayer = sp;
        java.util.Arrays.fill(keys, ItemStack.EMPTY);
        for (int r = 0; r < 3; r++) for (int c = 0; c < 9; c++) addSlot(new Slot(inv, 9 + r * 9 + c, 8 + c * 18, 140 + r * 18));
        for (int c = 0; c < 9; c++) addSlot(new Slot(inv, c, 8 + c * 18, 198));
        if (be != null && !inv.player.level().isClientSide) be.startOpen(inv.player);
    }

    @Override
    public void removed(Player p) {
        super.removed(p);
        if (be != null && !p.level().isClientSide) be.stopOpen(p);
    }

    @Override
    public boolean stillValid(Player p) {
        if (be == null) return true;     // the stash follows the player
        return !be.isRemoved() && p.distanceToSqr(be.getBlockPos().getX() + 1.0, be.getBlockPos().getY() + 0.5, be.getBlockPos().getZ() + 1.0) <= 100;
    }

    @Override
    public void broadcastChanges() {
        super.broadcastChanges();
        int ver = be != null ? be.ver : vault != null ? vault.rev : 0;
        if (vault != null && lastPlayer != null && ver != lastVer) {
            lastVer = ver;
            Net.toClient(lastPlayer, Net.sync(vault));
        }
    }

    @Override
    public ItemStack quickMoveStack(Player p, int idx) {
        if (p.level().isClientSide || vault == null) return ItemStack.EMPTY;
        Slot s = slots.get(idx);
        if (s == null || !s.hasItem()) return ItemStack.EMPTY;
        ItemStack rem = vault.insertAny(s.getItem().copy());
        s.set(rem);
        return ItemStack.EMPTY;
    }

    /** server: a click on vault cell i */
    void vclick(ServerPlayer p, int i, int button, boolean shift) {
        if (vault == null || i < 0 || i >= Vault.SLOTS || !stillValid(p)) return;
        Vault v = vault;
        ItemStack carried = getCarried();
        if (shift) {
            if (v.cnt[i] <= 0) return;
            ItemStack out = v.extractItem(i, v.keys[i].getMaxStackSize(), false);
            moveItemStackTo(out, 0, 36, true);
            if (!out.isEmpty()) v.insertItem(i, out, false);
        } else if (!carried.isEmpty()) {
            ItemStack in = carried.copy();
            if (button == 1) in.setCount(1);
            ItemStack rem = v.insertAny(in);
            int moved = in.getCount() - rem.getCount();
            carried.shrink(moved);
            setCarried(carried.isEmpty() ? ItemStack.EMPTY : carried);
            p.connection.send(new ClientboundContainerSetSlotPacket(-1, incrementStateId(), -1, getCarried()));
        } else if (v.cnt[i] > 0) {
            int max = v.keys[i].getMaxStackSize();
            int n = Math.min(v.cnt[i], max);
            if (button == 1) n = (n + 1) / 2;
            setCarried(v.extractItem(i, n, false));
            p.connection.send(new ClientboundContainerSetSlotPacket(-1, incrementStateId(), -1, getCarried()));
        }
    }

    /** client: new vault contents */
    public void apply(ItemStack[] k, int[] c) {
        for (int i = 0; i < Vault.SLOTS; i++) { keys[i] = k[i]; counts[i] = c[i]; }
    }
}

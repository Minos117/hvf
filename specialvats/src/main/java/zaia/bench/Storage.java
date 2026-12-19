package zaia.bench;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Container;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestBlockEntity;
import net.minecraft.world.level.block.entity.DispenserBlockEntity;
import net.minecraft.world.level.block.entity.HopperBlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.wrapper.InvWrapper;
import net.minecraftforge.items.wrapper.PlayerMainInvWrapper;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Item sources around the bench: chests, barrels, shulker boxes (+ configured modded storage), then the player's inventory. */
final class Storage {
    private final List<IItemHandler> chests = new ArrayList<>();
    private final List<BlockPos> poses = new ArrayList<>();

    private void put(IItemHandler h, BlockPos p) { chests.add(h); poses.add(p); }
    BlockPos posOf(int i) { return poses.get(i); }

    int sourceCount() { return chests.size(); }

    List<IItemHandler> handlers() { return chests; }

    /** no NBT, or only a harmless {Damage:0} (some mods stamp it on every tool/armor) */
    static boolean plainTag(ItemStack s) {
        if (!s.hasTag()) return true;
        var t = s.getTag();
        return t.size() == 1 && t.contains("Damage") && t.getInt("Damage") == 0;
    }

    static boolean usable(ItemStack s) { return !s.isEmpty() && plainTag(s) && !s.isDamaged(); }

    static Storage scan(ServerLevel level, BlockPos origin, Direction facing) {
        Storage st = new Storage();
        int r = BenchConfig.RADIUS.get();
        Vec3 c = Vec3.atCenterOf(origin);
        if (facing != null) { Direction right = facing.getCounterClockWise(); c = c.add(right.getStepX() * 0.5, 0.5, right.getStepZ() * 0.5); }
        double r2 = (double) r * r;
        Set<BlockPos> done = new HashSet<>();
        int x0 = ((int) Math.floor(c.x) - r) >> 4, x1 = ((int) Math.floor(c.x) + r) >> 4;
        int z0 = ((int) Math.floor(c.z) - r) >> 4, z1 = ((int) Math.floor(c.z) + r) >> 4;
        for (int cx = x0; cx <= x1; cx++) {
            for (int cz = z0; cz <= z1; cz++) {
                LevelChunk ch = level.getChunkSource().getChunkNow(cx, cz);
                if (ch == null) continue;
                for (BlockEntity be : new ArrayList<>(ch.getBlockEntities().values())) {
                    BlockPos p = be.getBlockPos();
                    if (Vec3.atCenterOf(p).distanceToSqr(c) > r2 || !done.add(p)) continue;
                    st.add(level, be, done);
                }
            }
        }
        return st;
    }

    private void add(ServerLevel level, BlockEntity be, Set<BlockPos> done) {
        BlockState s = be.getBlockState();
        BlockPos p = be.getBlockPos();
        if (be instanceof VaultBE vb) { if (vb.origin()) put(vb.vault, p); return; }
        if (be instanceof ChestBlockEntity && s.getBlock() instanceof ChestBlock cb) {
            Container ct = ChestBlock.getContainer(cb, s, level, p, true);
            if (ct != null) {
                if (s.getValue(ChestBlock.TYPE) != ChestType.SINGLE) done.add(p.relative(ChestBlock.getConnectedDirection(s)));
                put(new InvWrapper(ct), p);
            }
            return;
        }
        if (be instanceof RandomizableContainerBlockEntity rc && !(be instanceof HopperBlockEntity) && !(be instanceof DispenserBlockEntity)) {
            put(new InvWrapper(rc), p);
            return;
        }
        var key = ForgeRegistries.BLOCKS.getKey(s.getBlock());
        if (key == null) return;
        String id = key.toString();
        for (String pat : BenchConfig.EXTRA.get()) {
            boolean hit = pat.endsWith("*") ? id.startsWith(pat.substring(0, pat.length() - 1)) : id.equals(pat);
            if (hit) { be.getCapability(ForgeCapabilities.ITEM_HANDLER, null).ifPresent(h -> put(h, p)); return; }
        }
    }

    private static void tally(IItemHandler h, Map<Item, Integer> m) {
        for (int i = 0; i < h.getSlots(); i++) {
            ItemStack s = h.getStackInSlot(i);
            if (usable(s)) m.merge(s.getItem(), s.getCount(), Integer::sum);
        }
    }

    Map<Item, Integer> count(Player p) {
        Map<Item, Integer> m = new HashMap<>();
        for (IItemHandler h : chests) tally(h, m);
        tally(new PlayerMainInvWrapper(p.getInventory()), m);
        return m;
    }

    /** chests first, then the player's inventory; returns how many were (or would be) taken */
    int extract(Player p, Item item, int n, boolean sim) {
        int got = 0;
        List<IItemHandler> all = new ArrayList<>(chests);
        all.add(new PlayerMainInvWrapper(p.getInventory()));
        for (IItemHandler h : all) {
            for (int i = 0; i < h.getSlots() && got < n; i++) {
                ItemStack s = h.getStackInSlot(i);
                if (!usable(s) || s.getItem() != item) continue;
                got += h.extractItem(i, Math.min(n - got, s.getCount()), sim).getCount();
            }
            if (got >= n) break;
        }
        return got;
    }
}

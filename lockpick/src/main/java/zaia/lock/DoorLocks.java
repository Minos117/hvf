package zaia.lock;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.saveddata.SavedData;

import java.util.HashMap;
import java.util.Map;

/** doors have no block entity, so their locks are kept per dimension: lower-half position -> {level, open} */
public final class DoorLocks extends SavedData {
    private final Map<Long, int[]> map = new HashMap<>();

    public static DoorLocks get(ServerLevel l) {
        return l.getDataStorage().computeIfAbsent(DoorLocks::load, DoorLocks::new, "zaialock_doors");
    }

    /** the lower half's position: both halves share one lock */
    public static BlockPos low(BlockState s, BlockPos p) {
        return s.getBlock() instanceof DoorBlock && s.getValue(DoorBlock.HALF) == DoubleBlockHalf.UPPER ? p.below() : p;
    }

    public int level(BlockPos p) { int[] v = map.get(p.asLong()); return v == null ? 0 : v[0]; }
    public boolean isLocked(BlockPos p) { int[] v = map.get(p.asLong()); return v != null && v[0] > 0 && v[1] == 0; }
    public void set(BlockPos p, int lvl, boolean open) { map.put(p.asLong(), new int[]{lvl, open ? 1 : 0}); setDirty(); }

    public static DoorLocks load(CompoundTag t) {
        DoorLocks d = new DoorLocks();
        ListTag l = t.getList("d", Tag.TAG_COMPOUND);
        for (int i = 0; i < l.size(); i++) { CompoundTag c = l.getCompound(i); d.map.put(c.getLong("p"), new int[]{c.getInt("l"), c.getInt("o")}); }
        return d;
    }

    @Override
    public CompoundTag save(CompoundTag t) {
        ListTag l = new ListTag();
        map.forEach((k, v) -> { CompoundTag c = new CompoundTag(); c.putLong("p", k); c.putInt("l", v[0]); c.putInt("o", v[1]); l.add(c); });
        t.put("d", l);
        return t;
    }
}

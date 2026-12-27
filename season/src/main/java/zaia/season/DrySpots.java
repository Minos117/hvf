package zaia.season;

import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.saveddata.SavedData;

/** blocks that summer turned into coarse dirt; only these turn back into grass in the rainy season */
final class DrySpots extends SavedData {
    private final LongOpenHashSet set = new LongOpenHashSet();

    static DrySpots get(ServerLevel sl) {
        return sl.getDataStorage().computeIfAbsent(DrySpots::load, DrySpots::new, "zaiaseason_dry");
    }

    static DrySpots load(CompoundTag t) {
        DrySpots d = new DrySpots();
        for (long l : t.getLongArray("spots")) d.set.add(l);
        return d;
    }

    void add(BlockPos p) { if (set.size() < 400000 && set.add(p.asLong())) setDirty(); }

    boolean remove(BlockPos p) { boolean r = set.remove(p.asLong()); if (r) setDirty(); return r; }

    @Override
    public CompoundTag save(CompoundTag t) {
        t.putLongArray("spots", set.toLongArray());
        return t;
    }
}

package zaia.lock;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.ChestBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.ChestType;

/** lock data lives in the container's persistent data: {Rolled, Lvl, Open} */
public final class Locks {
    static final String KEY = "zaialock";
    public static final String[] NAMES = {"", "Novice", "Apprentice", "Adept", "Expert", "Master"};

    static CompoundTag data(BlockEntity be) { return be.getPersistentData().getCompound(KEY); }
    static void put(BlockEntity be, CompoundTag t) { be.getPersistentData().put(KEY, t); be.setChanged(); }

    static boolean isLocked(BlockEntity be) { CompoundTag t = data(be); return t.getInt("Lvl") > 0 && !t.getBoolean("Open"); }
    static int level(BlockEntity be) { return data(be).getInt("Lvl"); }
    static boolean rolled(BlockEntity be) { return data(be).getBoolean("Rolled"); }
    static boolean hasLootTable(BlockEntity be) { return be instanceof RandomizableContainerBlockEntity && be.saveWithoutMetadata().contains("LootTable"); }

    /** both halves of a double chest */
    static void apply(Level l, BlockPos p, int lvl, boolean open) {
        set(l.getBlockEntity(p), lvl, open);
        BlockState s = l.getBlockState(p);
        if (s.getBlock() instanceof ChestBlock && s.getValue(ChestBlock.TYPE) != ChestType.SINGLE) {
            Direction d = ChestBlock.getConnectedDirection(s);
            set(l.getBlockEntity(p.relative(d)), lvl, open);
        }
    }

    private static void set(BlockEntity be, int lvl, boolean open) {
        if (be == null) return;
        CompoundTag t = new CompoundTag();
        t.putBoolean("Rolled", true);
        t.putInt("Lvl", lvl);
        t.putBoolean("Open", open);
        put(be, t);
    }

    private Locks() { }
}

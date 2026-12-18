package zaia.lock;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.level.ChunkPos;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.DoorBlock;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.DoubleBlockHalf;
import net.minecraft.world.level.chunk.ChunkAccess;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.level.ChunkEvent;
import net.minecraftforge.event.level.ExplosionEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.List;

/** locks every natural chest and door when its chunk is first generated, and makes locked ones unbreakable */
@Mod.EventBusSubscriber(modid = "zaialock")
public final class LockWorld {
    private record Job(ServerLevel level, ChunkPos pos, int tries) { }
    private static final List<Job> QUEUE = new ArrayList<>();

    @SubscribeEvent
    public static void chunk(ChunkEvent.Load e) {
        if (e.isNewChunk() && e.getLevel() instanceof ServerLevel sl) QUEUE.add(new Job(sl, e.getChunk().getPos(), 0));
    }

    @SubscribeEvent
    public static void tick(TickEvent.ServerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || QUEUE.isEmpty()) return;
        List<Job> now = new ArrayList<>(QUEUE);
        QUEUE.clear();
        int done = 0;
        for (Job j : now) {
            if (done >= 8) { QUEUE.add(j); continue; }
            ChunkAccess c = j.level().getChunkSource().getChunkNow(j.pos().x, j.pos().z);
            if (c == null) { if (j.tries() < 40) QUEUE.add(new Job(j.level(), j.pos(), j.tries() + 1)); continue; }
            try { lockChunk(j.level(), c); } catch (Exception ex) { System.err.println("[zaialock] chunk lock failed: " + ex); }
            done++;
        }
    }

    private static int roll(ServerLevel l) {
        if (l.random.nextDouble() >= LockConfig.CHANCE.get()) return 0;
        return 1 + l.random.nextInt(LockConfig.MAX_LEVEL.get());
    }

    private static void lockChunk(ServerLevel l, ChunkAccess c) {
        for (BlockPos bp : new ArrayList<>(c.getBlockEntitiesPos())) {
            BlockEntity be = c.getBlockEntity(bp);
            if (!(be instanceof RandomizableContainerBlockEntity) || Locks.rolled(be) || !Locks.hasLootTable(be)) continue;
            Locks.apply(l, be.getBlockPos(), roll(l), false);
        }
        DoorLocks dl = null;
        LevelChunkSection[] secs = c.getSections();
        for (int i = 0; i < secs.length; i++) {
            LevelChunkSection sec = secs[i];
            if (sec.hasOnlyAir() || !sec.maybeHas(s -> s.getBlock() instanceof DoorBlock)) continue;
            int by = c.getSectionYFromSectionIndex(i) << 4;
            for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
                BlockState s = sec.getBlockState(x, y, z);
                if (!(s.getBlock() instanceof DoorBlock) || s.getValue(DoorBlock.HALF) != DoubleBlockHalf.LOWER) continue;
                int lvl = roll(l);
                if (lvl == 0) continue;
                if (dl == null) dl = DoorLocks.get(l);
                dl.set(new BlockPos(c.getPos().getMinBlockX() + x, by + y, c.getPos().getMinBlockZ() + z), lvl, false);
            }
        }
    }

    static boolean lockedAt(Level l, BlockPos p) {
        BlockState s = l.getBlockState(p);
        if (s.getBlock() instanceof DoorBlock) return l instanceof ServerLevel sl && DoorLocks.get(sl).isLocked(DoorLocks.low(s, p));
        BlockEntity be = l.getBlockEntity(p);
        return be instanceof RandomizableContainerBlockEntity && Locks.isLocked(be);
    }

    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void breakBlock(BlockEvent.BreakEvent e) {
        if (!(e.getLevel() instanceof Level l) || l.isClientSide || e.getPlayer().isCreative()) return;
        if (!lockedAt(l, e.getPos())) return;
        e.setCanceled(true);
        e.getPlayer().displayClientMessage(Component.translatable("msg.zaialock.nobreak"), true);
    }

    @SubscribeEvent
    public static void boom(ExplosionEvent.Detonate e) {
        Level l = e.getLevel();
        if (!l.isClientSide) e.getAffectedBlocks().removeIf(p -> lockedAt(l, p));
    }

    private LockWorld() { }
}

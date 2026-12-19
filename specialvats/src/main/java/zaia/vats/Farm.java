package zaia.vats;

import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.FarmBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.HashSet;
import java.util.Set;

/** Farmland never needs water: every couple of seconds all farmland near a player is set back to fully moist, so it neither dries out nor turns back into dirt. */
@Mod.EventBusSubscriber(modid = "specialvats")
public final class Farm {
    private static final int RADIUS = 6; // chunks around each player

    @SubscribeEvent
    public static void tick(TickEvent.LevelTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.level instanceof ServerLevel l) || l.getGameTime() % 40 != 0) return;
        Set<Long> done = new HashSet<>();
        for (ServerPlayer p : l.players()) {
            int cx = p.chunkPosition().x, cz = p.chunkPosition().z;
            for (int x = cx - RADIUS; x <= cx + RADIUS; x++) for (int z = cz - RADIUS; z <= cz + RADIUS; z++) {
                if (!done.add(((long) x << 32) ^ (z & 0xFFFFFFFFL))) continue;
                if (!(l.getChunkSource().getChunkNow(x, z) instanceof LevelChunk c)) continue;
                moisten(l, c);
            }
        }
    }

    private static void moisten(ServerLevel l, LevelChunk c) {
        LevelChunkSection[] secs = c.getSections();
        for (int i = 0; i < secs.length; i++) {
            LevelChunkSection sec = secs[i];
            if (sec.hasOnlyAir() || !sec.maybeHas(s -> s.is(Blocks.FARMLAND))) continue;
            int by = c.getSectionYFromSectionIndex(i) << 4;
            for (int x = 0; x < 16; x++) for (int y = 0; y < 16; y++) for (int z = 0; z < 16; z++) {
                BlockState s = sec.getBlockState(x, y, z);
                if (!s.is(Blocks.FARMLAND) || s.getValue(FarmBlock.MOISTURE) >= 7) continue;
                l.setBlock(new BlockPos(c.getPos().getMinBlockX() + x, by + y, c.getPos().getMinBlockZ() + z), s.setValue(FarmBlock.MOISTURE, 7), 2);
            }
        }
    }

    private Farm() { }
}

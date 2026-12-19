package zaia.vats;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.world.entity.monster.Monster;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.*;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.chunk.LevelChunk;
import net.minecraft.world.level.chunk.LevelChunkSection;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Right-click a bed (any time of day): choose how many hours to sleep. Time moves forward, you heal, the bed becomes your spawn and nearby crops grow. */
@Mod.EventBusSubscriber(modid = "specialvats")
public final class Sleep {
    private static final Map<UUID, BlockPos> PENDING = new HashMap<>();
    static final int MAX_HOURS = 12, ROLLS_PER_HOUR = 8, CHUNKS = 4;

    private Sleep() { }

    @SubscribeEvent
    public static void bed(PlayerInteractEvent.RightClickBlock e) {
        if (!(e.getEntity() instanceof ServerPlayer p) || e.getHand() != net.minecraft.world.InteractionHand.MAIN_HAND) return;
        if (p.isShiftKeyDown()) return;
        Level l = e.getLevel();
        if (l.dimension() != Level.OVERWORLD || !(l.getBlockState(e.getPos()).getBlock() instanceof BedBlock)) return;
        e.setCanceled(true);
        e.setCancellationResult(net.minecraft.world.InteractionResult.SUCCESS);
        PENDING.put(p.getUUID(), e.getPos().immutable());
        Net.CH.send(PacketDistributor.PLAYER.with(() -> p), new Net.SleepOpen(e.getPos()));
    }

    private static final class Job { final BlockPos bed; final int hours; int left = 100; Job(BlockPos b, int h) { bed = b; hours = h; } }
    private static final Map<UUID, Job> ACTIVE = new HashMap<>();

    /** the player lies down in the bed (any time of day) and, after the fade (5 s), the hours pass */
    static void sleep(ServerPlayer p, int hours) {
        BlockPos bed = PENDING.remove(p.getUUID());
        if (bed == null || hours < 1 || hours > MAX_HOURS || ACTIVE.containsKey(p.getUUID())) return;
        ServerLevel l = p.serverLevel();
        if (l.dimension() != Level.OVERWORLD || p.distanceToSqr(bed.getX() + .5, bed.getY(), bed.getZ() + .5) > 64 || !(l.getBlockState(bed).getBlock() instanceof BedBlock)) return;
        if (!l.getEntitiesOfClass(Monster.class, new AABB(bed).inflate(8, 5, 8), m -> m.isPreventingPlayerRest(p)).isEmpty()) {
            p.displayClientMessage(Component.translatable("specialvats.sleep.monsters"), true);
            return;
        }
        if (l.getBlockState(bed).getValue(BedBlock.OCCUPIED)) return;
        ACTIVE.put(p.getUUID(), new Job(bed, hours));
        p.startSleeping(bed);
    }

    /** vanilla wakes a sleeper straight away in daytime; let our sleepers stay in bed */
    @SubscribeEvent
    public static void timeCheck(net.minecraftforge.event.entity.player.SleepingTimeCheckEvent e) {
        if (ACTIVE.containsKey(e.getEntity().getUUID())) e.setResult(net.minecraftforge.eventbus.api.Event.Result.ALLOW);
    }

    @SubscribeEvent
    public static void tick(net.minecraftforge.event.TickEvent.PlayerTickEvent e) {
        if (e.phase != net.minecraftforge.event.TickEvent.Phase.END || !(e.player instanceof ServerPlayer p)) return;
        Job j = ACTIVE.get(p.getUUID());
        if (j == null) return;
        if (!p.isSleeping()) { ACTIVE.remove(p.getUUID()); return; }   // woken early (hurt etc.): nothing happens
        if (--j.left > 0) return;
        ACTIVE.remove(p.getUUID());
        ServerLevel l = p.serverLevel();
        p.setRespawnPosition(l.dimension(), j.bed, p.getYRot(), false, true);
        l.setDayTime(l.getDayTime() + j.hours * 1000L);
        p.getStats().setValue(p, Stats.CUSTOM.get(Stats.TIME_SINCE_REST), 0);
        p.heal(j.hours * 2f);
        p.getFoodData().addExhaustion(j.hours * 0.5f);
        if (j.hours >= 6 && (l.isRaining() || l.isThundering())) l.setWeatherParameters(24000, 0, false, false);
        int n = grow(l, p, j.hours);
        p.stopSleepInBed(false, true);
        p.displayClientMessage(Component.translatable("specialvats.sleep.done", j.hours, n), true);
    }

    private static boolean growable(Block b) {
        return b instanceof CropBlock || b instanceof StemBlock || b instanceof SaplingBlock || b instanceof NetherWartBlock
                || b instanceof SweetBerryBushBlock || b instanceof CocoaBlock;
    }

    /** grows every plant within CHUNKS chunks of the player; returns how many plants were touched */
    private static int grow(ServerLevel l, ServerPlayer p, int hours) {
        int rolls = hours * ROLLS_PER_HOUR, count = 0, cx = p.chunkPosition().x, cz = p.chunkPosition().z;
        var r = l.getRandom();
        for (int x = cx - CHUNKS; x <= cx + CHUNKS; x++) for (int z = cz - CHUNKS; z <= cz + CHUNKS; z++) {
            LevelChunk c = l.getChunkSource().getChunkNow(x, z);
            if (c == null) continue;
            LevelChunkSection[] secs = c.getSections();
            for (int i = 0; i < secs.length; i++) {
                LevelChunkSection sec = secs[i];
                if (sec.hasOnlyAir() || !sec.maybeHas(s -> growable(s.getBlock()))) continue;
                int by = c.getSectionYFromSectionIndex(i) << 4;
                for (int bx = 0; bx < 16; bx++) for (int y = 0; y < 16; y++) for (int bz = 0; bz < 16; bz++) {
                    BlockState s = sec.getBlockState(bx, y, bz);
                    if (!growable(s.getBlock())) continue;
                    BlockPos pos = new BlockPos(c.getPos().getMinBlockX() + bx, by + y, c.getPos().getMinBlockZ() + bz);
                    count++;
                    if (s.getBlock() instanceof CropBlock cb) {   // crops grow at night too: ~1 stage every 8 rolls
                        int add = 0;
                        for (int k = 0; k < rolls; k++) if (r.nextInt(8) == 0) add++;
                        int age = Math.min(cb.getMaxAge(), cb.getAge(s) + add);
                        if (age != cb.getAge(s)) l.setBlock(pos, cb.getStateForAge(age), 2);
                    } else for (int k = 0; k < rolls; k++) {
                        BlockState cur = l.getBlockState(pos);
                        if (!growable(cur.getBlock())) break;
                        cur.randomTick(l, pos, r);
                    }
                }
            }
        }
        return count;
    }
}

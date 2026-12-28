package zaia.season;

import it.unimi.dsi.fastutil.longs.LongArrayList;
import it.unimi.dsi.fastutil.longs.LongOpenHashSet;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.saveddata.SavedData;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Rain leaves puddles in low spots. A puddle fills its hollow up to the rim; if rain keeps coming and nothing drains it, the water
 * spills over the rim and floods the surroundings. Puddles seep away through soil, sand and gravel, evaporate slowly on hard ground,
 * and vanish quickly next to a drain (iron bars, hopper, iron trapdoor). Only water placed by this system is ever removed:
 * lakes, rivers, oceans and player-placed water are never touched.
 */
final class Puddles {
    /** every source block this system placed */
    static final class Data extends SavedData {
        private final LongArrayList list = new LongArrayList();
        private final LongOpenHashSet set = new LongOpenHashSet();

        static Data get(ServerLevel sl) { return sl.getDataStorage().computeIfAbsent(Data::load, Data::new, "zaiaseason_puddles"); }

        static Data load(CompoundTag t) {
            Data d = new Data();
            for (long l : t.getLongArray("p")) if (d.set.add(l)) d.list.add(l);
            return d;
        }

        boolean has(BlockPos p) { return set.contains(p.asLong()); }
        int size() { return list.size(); }
        long at(int i) { return list.getLong(i); }

        boolean add(BlockPos p) {
            if (list.size() >= 30000 || !set.add(p.asLong())) return false;
            list.add(p.asLong()); setDirty(); return true;
        }

        /** forget a puddle block that something else already removed */
        boolean drop(BlockPos p) {
            if (!set.contains(p.asLong())) return false;
            removeAt(list.indexOf(p.asLong()));
            return true;
        }

        void removeAt(int i) {
            long l = list.getLong(i), last = list.removeLong(list.size() - 1);
            if (i < list.size()) list.set(i, last);
            set.remove(l); setDirty();
        }

        @Override public CompoundTag save(CompoundTag t) { t.putLongArray("p", list.toLongArray()); return t; }
    }

    /** rain water never makes new infinite sources next to it (they would be untracked and never dry) */
    @SubscribeEvent
    public void noSpread(net.minecraftforge.event.level.BlockEvent.CreateFluidSourceEvent e) {
        if (e.getLevel() instanceof ServerLevel sl && sl.dimension() == Level.OVERWORLD && Data.get(sl).has(e.getPos()))
            e.setResult(net.minecraftforge.eventbus.api.Event.Result.DENY);
    }

    @SubscribeEvent
    public void tick(TickEvent.LevelTickEvent e) {
        if (!Cfg.PUDDLES || e.phase != TickEvent.Phase.END || !(e.level instanceof ServerLevel sl) || sl.dimension() != Level.OVERWORLD) return;
        long t = sl.getGameTime();
        if (t % 10 != 0) return;
        Data d = Data.get(sl);
        RandomSource r = sl.random;
        if (sl.isRaining()) fill(sl, d, r);
        settle(sl, d, r);
    }

    private static int surface(ServerLevel sl, int x, int z) { return sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z); }

    private static void fill(ServerLevel sl, Data d, RandomSource r) {
        double mul = Season.now() == Season.RAINY ? 2.0 : 1.0;
        for (ServerPlayer p : sl.players()) {
            if (p.isSpectator()) continue;
            for (int i = 0; i < Cfg.PUDDLE_SAMPLES; i++) {
                int x = p.getBlockX() + r.nextInt(Cfg.PUDDLE_RADIUS * 2 + 1) - Cfg.PUDDLE_RADIUS;
                int z = p.getBlockZ() + r.nextInt(Cfg.PUDDLE_RADIUS * 2 + 1) - Cfg.PUDDLE_RADIUS;
                if (!sl.hasChunksAt(x - 1, 0, z - 1, x + 1, 0, z + 1)) continue;
                int y = surface(sl, x, z);
                BlockPos pos = new BlockPos(x, y, z);
                if (!sl.canSeeSky(pos)) continue;
                if (sl.getBiome(pos).value().getPrecipitationAt(pos) != Biome.Precipitation.RAIN) continue;
                BlockState here = sl.getBlockState(pos);
                boolean free = here.isAir() || (here.canBeReplaced() && here.getFluidState().isEmpty() && !here.is(Blocks.SNOW));
                if (!free) continue;
                BlockPos below = pos.below();
                BlockState bs = sl.getBlockState(below);
                boolean onPuddle = d.has(below);
                if (!onPuddle && (!bs.isFaceSturdy(sl, below, Direction.UP) || !bs.getFluidState().isEmpty())) continue; // natural water below: leave lakes alone
                int[][] nb = {{1, 0}, {-1, 0}, {0, 1}, {0, -1}};
                int hmin = Integer.MAX_VALUE;
                boolean wall = false; // a higher neighbour that is terrain, not another puddle
                for (int[] o : nb) {
                    int h = surface(sl, x + o[0], z + o[1]);
                    hmin = Math.min(hmin, h);
                    if (h > y && !sl.getBlockState(new BlockPos(x + o[0], h - 1, z + o[1])).is(Blocks.WATER)) wall = true;
                }
                if (hmin < y) continue; // water would run downhill
                if (!onPuddle) {
                    if (wall && r.nextDouble() < Cfg.PUDDLE_CHANCE * mul) put(sl, d, pos); // low spot: rain pools
                } else if (Cfg.FLOOD && stack(d, below) < Cfg.FLOOD_DEPTH && r.nextDouble() < Cfg.FLOOD_CHANCE * mul) {
                    put(sl, d, pos); // pool already full and still raining: it rises and spills
                }
            }
        }
    }

    private static int stack(Data d, BlockPos p) {
        int n = 0;
        BlockPos.MutableBlockPos m = p.mutable();
        while (n < 16 && d.has(m)) { n++; m.move(Direction.DOWN); }
        return n;
    }

    private static void put(ServerLevel sl, Data d, BlockPos pos) {
        if (d.add(pos)) sl.setBlock(pos, Blocks.WATER.defaultBlockState(), 3);
    }

    private static boolean isDrain(BlockState s) { return s.is(Blocks.IRON_BARS) || s.is(Blocks.HOPPER) || s.is(Blocks.IRON_TRAPDOOR); }

    /** iron bars, hopper or iron trapdoor within 3 blocks sideways (and 2 below to 1 above) pull the puddle in */
    private static boolean nearDrain(ServerLevel sl, BlockPos p) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) for (int dy = -2; dy <= 1; dy++)
            if (isDrain(sl.getBlockState(m.set(p.getX() + dx, p.getY() + dy, p.getZ() + dz)))) return true;
        return false;
    }

    private static boolean permeable(BlockState s) {
        return s.is(BlockTags.DIRT) || s.is(BlockTags.SAND) || s.is(Blocks.GRAVEL) || s.is(Blocks.FARMLAND) || s.is(Blocks.DIRT_PATH);
    }

    private static void settle(ServerLevel sl, Data d, RandomSource r) {
        boolean rain = sl.isRaining();
        int picks = Math.min(Cfg.SETTLE_PICKS, d.size());
        for (int i = 0; i < picks && d.size() > 0; i++) {
            int idx = r.nextInt(d.size());
            BlockPos pos = BlockPos.of(d.at(idx));
            if (!sl.hasChunksAt(pos.offset(-1, 0, -1), pos.offset(1, 0, 1))) continue;
            BlockState st = sl.getBlockState(pos);
            if (st.is(Blocks.ICE)) continue; // frozen puddle keeps its entry
            if (!st.is(Blocks.WATER) || !st.getFluidState().isSource()) { d.removeAt(idx); continue; }
            boolean drain = Cfg.DRAIN && nearDrain(sl, pos);
            if (!drain && d.has(pos.above())) continue; // only the top of a stack dries first (a drain sucks any layer)
            boolean go = drain;
            if (!go) {
                BlockPos g = pos.below();
                int guard = 0;
                while (guard++ < 16 && d.has(g)) g = g.below();
                if (permeable(sl.getBlockState(g))) go = r.nextDouble() < Cfg.SEEP * (rain ? 0.3 : 1.0);
                else go = !rain && r.nextDouble() < Cfg.EVAP;
            }
            if (!go) continue;
            sl.setBlock(pos, Blocks.AIR.defaultBlockState(), 3);
            d.removeAt(idx);
            if (drain) {
                sl.sendParticles(ParticleTypes.BUBBLE, pos.getX() + 0.5, pos.getY() + 0.3, pos.getZ() + 0.5, 6, 0.3, 0.1, 0.3, 0.02);
                if (r.nextInt(4) == 0) sl.playSound(null, pos, SoundEvents.BUCKET_EMPTY, SoundSource.BLOCKS, 0.3f, 0.6f);
            }
        }
    }
}

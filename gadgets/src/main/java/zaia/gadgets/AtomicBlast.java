package zaia.gadgets;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * The Fusion Atomic X blast. Nothing happens in one tick: the shock wave walks outwards column by column (nearest first) inside a time
 * budget per tick, so even a 192 block radius does not freeze the game. Zones: crater to bedrock, flattened ground, stripped leaves,
 * scattered scorching and cracks. Afterwards a radiation field stays in the area.
 */
public final class AtomicBlast {
    /** the CI self test runs the same code on a 4x smaller map */
    /** blast radius in blocks: config/zaiagadgets-atomic-radius.txt (one number, 32..250, default 192) */
    static int defaultRadius() {
        if (System.getenv("ZAIA_AUTOTEST") != null) return 48;
        try {
            java.nio.file.Path f = net.minecraftforge.fml.loading.FMLPaths.CONFIGDIR.get().resolve("zaiagadgets-atomic-radius.txt");
            if (!java.nio.file.Files.exists(f)) { java.nio.file.Files.writeString(f, "192\n"); return 192; }
            return Math.max(32, Math.min(250, Integer.parseInt(java.nio.file.Files.readString(f).trim())));
        } catch (Throwable t) { return 192; }
    }
    static final int RAD_TICKS = 20 * 60 * 20;
    static final List<AtomicBlast> ACTIVE = new ArrayList<>();
    static final List<Zone> ZONES = new ArrayList<>();
    private static final java.util.Map<Integer, int[]> ORDERS = new java.util.HashMap<>();
    private static java.lang.reflect.Method RADM;
    /** asks the server to load a chunk for a while, it expires on its own */
    static final net.minecraft.server.level.TicketType<net.minecraft.world.level.ChunkPos> TICKET = net.minecraft.server.level.TicketType.create("zaiaatom", java.util.Comparator.comparingLong(net.minecraft.world.level.ChunkPos::toLong), 1200);

    final ServerLevel level;
    final BlockPos c;
    final double K;
    final int R, CRATER, BLAST, LEAF, DEPTH, THERMAL;
    int[] order;
    int idx, wait, pass;
    List<Integer> retry = new ArrayList<>();
    final java.util.Set<Long> asked = new java.util.HashSet<>();

    private void want(int cx, int cz) {
        var cp = new net.minecraft.world.level.ChunkPos(cx, cz);
        asked.add(cp.toLong());
        level.getChunkSource().addRegionTicket(TICKET, cp, 0, cp);
    }
    long age;

    static final class Zone {
        final ServerLevel level; final Vec3 c; final int R; int left = RAD_TICKS, age;
        Zone(ServerLevel l, Vec3 c, int r) { level = l; this.c = c; R = r; }
    }

    private AtomicBlast(ServerLevel l, BlockPos c, int radius) {
        level = l; this.c = c;
        K = 192.0 / radius;
        R = radius; CRATER = (int) (80 / K); BLAST = (int) (125 / K); LEAF = (int) (130 / K);
        DEPTH = (int) Math.min(60, 50 / K); THERMAL = (int) (170 / K);
        order = order(R);
    }

    private static int[] order(int R) {
        int[] cached = ORDERS.get(R);
        if (cached != null) return cached;
        long[] a = new long[(2 * R + 1) * (2 * R + 1)];
        int n = 0;
        for (int dx = -R; dx <= R; dx++) for (int dz = -R; dz <= R; dz++) {
            int d2 = dx * dx + dz * dz;
            if (d2 <= R * R) a[n++] = ((long) d2 << 20) | ((dx + R) * 512 + (dz + R));
        }
        Arrays.sort(a, 0, n);
        int[] o = new int[n];
        for (int i = 0; i < n; i++) o[i] = (int) (a[i] & 0xFFFFF);
        ORDERS.put(R, o);
        return o;
    }

    static void rad(ServerPlayer p, int n) {
        try {
            if (RADM == null) RADM = Class.forName("zaia.vats.Rad").getMethod("add", ServerPlayer.class, int.class);
            RADM.invoke(null, p, n);
        } catch (Throwable t) {
            p.addEffect(new net.minecraft.world.effect.MobEffectInstance(net.minecraft.world.effect.MobEffects.POISON, 100, 1));
        }
    }

    public static void start(ServerLevel sl, Vec3 p, int radius) {
        radius = Math.max(32, Math.min(250, radius));
        AtomicBlast bl = new AtomicBlast(sl, BlockPos.containing(p), radius);
        final int R = bl.R, BLAST = bl.BLAST, THERMAL = bl.THERMAL;
        final double K = bl.K;
        ACTIVE.add(bl);
        ZONES.add(new Zone(sl, p, R));
        sl.playSound(null, p.x, p.y, p.z, SoundEvents.GENERIC_EXPLODE, SoundSource.BLOCKS, 300f, 0.4f);
        sl.playSound(null, p.x, p.y, p.z, SoundEvents.LIGHTNING_BOLT_THUNDER, SoundSource.BLOCKS, 300f, 0.5f);
        for (ServerPlayer pl : sl.players()) {
            double d = Math.sqrt(pl.distanceToSqr(p));
            if (d < 400) {
                sl.sendParticles(pl, ParticleTypes.FLASH, true, p.x, p.y + 2, p.z, 8, 1, 1, 1, 0);
                sl.sendParticles(pl, ParticleTypes.EXPLOSION_EMITTER, true, p.x, p.y + 2, p.z, 6, 6, 3, 6, 0);
            }
            if (d < R) rad(pl, (int) (100 + 900 * Math.pow(1 - d / R, 2)));
        }
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new AABB(p.x - THERMAL, p.y - THERMAL, p.z - THERMAL, p.x + THERMAL, p.y + THERMAL, p.z + THERMAL))) {
            double d = Math.sqrt(e.distanceToSqr(p));
            if (d >= THERMAL) continue;
            double f = 1 - d / THERMAL;
            e.setSecondsOnFire((int) (6 + 40 * f));
            e.hurt(sl.damageSources().onFire(), (float) (4 + 120 * f * f));
        }
        for (LivingEntity e : sl.getEntitiesOfClass(LivingEntity.class, new AABB(p.x - BLAST, p.y - BLAST, p.z - BLAST, p.x + BLAST, p.y + BLAST, p.z + BLAST))) {
            double d = Math.sqrt(e.distanceToSqr(p));
            if (d >= BLAST) continue;
            e.hurt(sl.damageSources().explosion(null), d < 40.0 / K ? 1000f : (float) (300 * (1 - d / BLAST) + 2));
            if (d < 80.0 / K) e.setSecondsOnFire(10);
        }
    }

    // ---------------- per column work ----------------
    private void column(int packed) {
        int dx = packed / 512 - R, dz = packed % 512 - R;
        int x = c.getX() + dx, z = c.getZ() + dz;
        if (level.getChunkSource().getChunkNow(x >> 4, z >> 4) == null) {
            if (!asked.contains(net.minecraft.world.level.ChunkPos.asLong(x >> 4, z >> 4))) want(x >> 4, z >> 4);
            retry.add(packed); return;
        }
        double d = Math.sqrt(dx * dx + dz * dz);
        int minY = level.getMinBuildHeight();
        int top = level.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        int ground = level.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1;
        if (top <= minY + 5) return;
        ground = Math.min(ground, top);
        RandomSource rnd = level.random;
        if (d <= CRATER) {
            double q = 1 - (d / CRATER) * (d / CRATER);
            double f = q * Math.sqrt(q);
            // the bowl is measured from the ground level at ground zero, so buildings and hills inside it are cut away too
            int low = Math.max(minY + 6, Math.min(ground, (int) Math.round(c.getY() - 2 - DEPTH * f)));
            clear(x, z, low, top);
        } else if (d <= BLAST) {
            double tt = (d - CRATER) / (BLAST - CRATER);
            int depth = (int) Math.max(0, Math.min(Math.round(4 * (1 - tt)) + 1, (int) ((d - CRATER) * K / 2)));
            clear(x, z, ground - depth + 1, top);
            if (d > CRATER + 22.0 / K && rnd.nextInt(25) == 0) { BlockPos fp = new BlockPos(x, ground - depth + 2, z); if (level.getBlockState(fp).isAir()) level.setBlock(fp, Blocks.FIRE.defaultBlockState(), 2 | 16); }
        } else {
            if (d <= THERMAL || d < R) {
                // blast wave shatters buildings: most frail blocks vanish, some stay as ruined skeleton
                double pb = d <= THERMAL ? 0.9 * (1 - (d - BLAST) / (double) (THERMAL - BLAST)) + 0.15 : 0.0;
                double pg = d <= THERMAL ? 0.95 : 0.6 * (1 - (d - THERMAL) / (double) (R - THERMAL));
                BlockPos.MutableBlockPos mp = new BlockPos.MutableBlockPos();
                for (int y = top; y > ground - 22 && y > minY + 5; y--) {
                    mp.set(x, y, z);
                    BlockState bs = level.getBlockState(mp);
                    if (bs.isAir()) continue;
                    boolean glass = bs.is(BlockTags.IMPERMEABLE);
                    if (glass ? rnd.nextDouble() < pg : (pb > 0 && frail(bs) && rnd.nextDouble() < Math.min(0.97, pb + Math.max(0, y - ground + 8) * 0.01)))
                        level.setBlock(mp, Blocks.AIR.defaultBlockState(), 2 | 16);
                }
            }
            if (d <= THERMAL) {
                double th = 1 - d / THERMAL;
                for (int y = top; y > ground; y--) {
                    BlockPos q = new BlockPos(x, y, z);
                    if (level.getBlockState(q).is(BlockTags.LOGS)) {
                        // blast wave fells the trunk, a short burning stump may stay
                        if (y > ground + 1 + (rnd.nextInt(3) == 0 ? 1 : 0)) level.setBlock(q, Blocks.AIR.defaultBlockState(), 2 | 16);
                        else if (level.getBlockState(q.above()).isAir() && rnd.nextDouble() < 0.5 + th) level.setBlock(q.above(), Blocks.FIRE.defaultBlockState(), 2 | 16);
                    }
                }
                if (rnd.nextDouble() < 0.06 * (0.3 + th)) { BlockPos fp = new BlockPos(x, ground + 1, z); if (level.getBlockState(fp).isAir()) level.setBlock(fp, Blocks.FIRE.defaultBlockState(), 2 | 16); }
            }
            double p = d <= LEAF ? 1 : 1 - (d - LEAF) / (R - LEAF);
            if (rnd.nextDouble() < p) {
                for (int y = top; y > ground; y--) {
                    BlockPos q = new BlockPos(x, y, z);
                    BlockState s = level.getBlockState(q);
                    if (!s.isAir() && (s.is(BlockTags.LEAVES) || s.canBeReplaced() || s.is(BlockTags.FLOWERS))) level.setBlock(q, Blocks.AIR.defaultBlockState(), 2 | 16);
                }
            }
            if (rnd.nextDouble() < p * 0.7) {
                BlockPos g = new BlockPos(x, ground, z);
                BlockState s = level.getBlockState(g);
                if (s.is(Blocks.GRASS_BLOCK) || s.is(Blocks.PODZOL) || s.is(Blocks.MYCELIUM)) level.setBlock(g, Blocks.COARSE_DIRT.defaultBlockState(), 2 | 16);
            }
        }
        if ((d > CRATER + 24.0 / K && d < 170.0 / K && crack(x, z)) || ray(dx, dz, d)) {
            int h = (x * 73856093) ^ (z * 19349663);
            clear(x, z, ground - 3 - Math.floorMod(h, 8), ground);
        }
    }

    private static boolean frail(BlockState s) {
        return s.is(BlockTags.PLANKS) || s.is(BlockTags.WOODEN_STAIRS) || s.is(BlockTags.WOODEN_SLABS) || s.is(BlockTags.WOODEN_DOORS)
            || s.is(BlockTags.WOODEN_FENCES) || s.is(BlockTags.WOODEN_TRAPDOORS) || s.is(BlockTags.WOOL) || s.is(BlockTags.BEDS)
            || s.is(BlockTags.STAIRS) || s.is(BlockTags.SLABS) || s.is(BlockTags.WALLS) || s.is(BlockTags.DOORS) || s.is(BlockTags.FENCES)
            || s.is(Blocks.COBBLESTONE) || s.is(Blocks.MOSSY_COBBLESTONE) || s.is(Blocks.STONE_BRICKS) || s.is(Blocks.BRICKS)
            || s.is(Blocks.TORCH) || s.is(Blocks.WALL_TORCH) || s.is(Blocks.LANTERN) || s.is(Blocks.BOOKSHELF) || s.is(Blocks.HAY_BLOCK);
    }

    /** long jagged scorch/crack streaks running outwards from the crater, each ray has its own length */
    private boolean ray(int dx, int dz, double d) {
        if (d < CRATER + 24.0 / K || d > R) return false;
        double dn = d * K;
        double t = Math.atan2(dz, dx) / (2 * Math.PI) * 26 + 0.4 * Math.sin(dn * 0.045 + Math.atan2(dz, dx) * 3);
        long i = Math.round(t);
        double lat = Math.abs(t - i) * 2 * Math.PI / 26 * d;
        int h = Math.floorMod((int) i * 73856093 ^ 0x5bd1e995, 1000);
        double len = (115 + h % 77) / (double) K;
        return d < len && lat < Math.max(1.0, (2.2 - 1.2 * d / len) / K * (K > 1 ? 1.5 : 1));
    }

    private static boolean crack(int x, int z) {
        return Math.abs(Math.sin(x * 0.11 + Math.sin(z * 0.07) * 2.0) * Math.sin(z * 0.13 + Math.sin(x * 0.05) * 2.0)) < 0.015;
    }

    private void clear(int x, int z, int low, int top) {
        int floor = level.getMinBuildHeight() + 4;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int y = top; y >= low && y > floor; y--) {
            m.set(x, y, z);
            BlockState s = level.getBlockState(m);
            if (!s.isAir() && !s.is(Blocks.BEDROCK)) level.setBlock(m, Blocks.AIR.defaultBlockState(), 2 | 16);
        }
    }

    // ---------------- ticking ----------------

    /** the mushroom cloud stays up about 4 minutes (3 min full, then it thins out) */
    static final int CLOUD = 4800;
    static final int FALLOUT = 6000;
    static void cloud(Zone z) {
        int age = z.age;
        double f = age < 3000 ? 1 : Math.max(0, 1 - (age - 3000) / 1800.0);
        double h = Math.min(130, age * 0.4);
        double capR = Math.min(48, 6 + age * 0.03);
        ServerLevel level = z.level;
        double cx = z.c.x, cy = z.c.y, cz = z.c.z;
        RandomSource rnd = level.random;
        // orange fire colour cooling to dark brown as the cloud ages
        double cool = Math.min(1, age / 2400.0);
        var orange = new net.minecraft.core.particles.DustParticleOptions(new org.joml.Vector3f(1f - 0.55f * (float) cool, 0.45f - 0.25f * (float) cool, 0.08f), 4f);
        for (ServerPlayer pl : level.players()) if (pl.distanceToSqr(cx, cy, cz) < 400 * 400) {
            if (age < 1500) level.sendParticles(pl, ParticleTypes.FLAME, true, cx, cy + h * 0.35, cz, 30, 3 + capR / 10, h * 0.35, 3 + capR / 10, 0.04);
            // stem: orange glow inside the smoke
            level.sendParticles(pl, orange, true, cx, cy + h * 0.5, cz, (int) (70 * f) + 1, 3.5 + capR / 14, h * 0.5, 3.5 + capR / 14, 0);
            level.sendParticles(pl, ParticleTypes.LARGE_SMOKE, true, cx, cy + h * 0.5, cz, (int) (60 * f) + 1, 4.5 + capR / 12, h * 0.5, 4.5 + capR / 12, 0.01);
            level.sendParticles(pl, ParticleTypes.CAMPFIRE_COSY_SMOKE, true, cx, cy + h * 0.5, cz, (int) (10 * f), 4, h * 0.5, 4, 0.005);
            // cap: orange rolling ring plus a filled dome
            for (int k = 0; k < 18; k++) {
                if (rnd.nextDouble() > f) continue;
                double a = k * Math.PI / 9 + age * 0.01;
                level.sendParticles(pl, orange, true, cx + Math.cos(a) * capR, cy + h, cz + Math.sin(a) * capR, 6, 4, 4, 4, 0);
                level.sendParticles(pl, orange, true, cx + Math.cos(a) * capR * 0.7, cy + h + capR * 0.35, cz + Math.sin(a) * capR * 0.7, 5, 5, 3, 5, 0);
                level.sendParticles(pl, ParticleTypes.CAMPFIRE_SIGNAL_SMOKE, true, cx + Math.cos(a) * capR, cy + h, cz + Math.sin(a) * capR, 3, 4, 4, 4, 0.004);
                level.sendParticles(pl, ParticleTypes.LARGE_SMOKE, true, cx + Math.cos(a) * capR * 0.7, cy + h + capR * 0.35, cz + Math.sin(a) * capR * 0.7, 4, 5, 3, 5, 0.004);
            }
            if (age < 300) level.sendParticles(pl, ParticleTypes.CAMPFIRE_COSY_SMOKE, true, cx, cy + 2, cz, 40, Math.min(z.R, age * 0.4), 1.5, Math.min(z.R, age * 0.4), 0.02);
        }
    }

    /** green radioactive dust drifting down around players inside the zone, for about 5 minutes */
    static void fallout(Zone z) {
        double f = Math.max(0.15, 1 - z.age / (double) FALLOUT);
        var dust = new net.minecraft.core.particles.BlockParticleOption(ParticleTypes.FALLING_DUST, Blocks.LIME_CONCRETE_POWDER.defaultBlockState());
        for (ServerPlayer pl : z.level.players()) {
            if (pl.distanceToSqr(z.c.x, pl.getY(), z.c.z) > (double) z.R * z.R) continue;
            z.level.sendParticles(pl, dust, true, pl.getX(), pl.getY() + 14, pl.getZ(), (int) (28 * f) + 2, 22, 8, 22, 0);
            z.level.sendParticles(pl, ParticleTypes.ASH, true, pl.getX(), pl.getY() + 8, pl.getZ(), (int) (20 * f) + 2, 20, 8, 20, 0);
        }
    }

    private boolean step() {
        age++;
        long end = System.nanoTime() + 18_000_000L;
        while (idx < order.length && System.nanoTime() < end) column(order[idx++]);
        if (idx < order.length) return false;
        if (!retry.isEmpty() && pass < 12) {
            if (wait == 0) for (long l : asked) want((int) l, (int) (l >> 32));
            if (++wait >= 40) {
                order = retry.stream().mapToInt(Integer::intValue).toArray();
                retry = new ArrayList<>();
                idx = 0; pass++; wait = 0;
            }
            return false;
        }
        return true;
    }

    static void tickAll(MinecraftServer srv) {
        ACTIVE.removeIf(AtomicBlast::step);
        for (Zone z : ZONES) if (z.age < FALLOUT) { z.age++; if (z.age < CLOUD && z.age % 3 == 0) cloud(z); if (z.age % 5 == 0) fallout(z); }
        if (ZONES.isEmpty() || srv.getTickCount() % 20 != 0) return;
        ZONES.removeIf(z -> {
            z.left -= 20;
            double life = z.left / (double) RAD_TICKS;
            for (ServerPlayer p : srv.getPlayerList().getPlayers()) {
                if (p.level() != z.level) continue;
                double d = Math.sqrt(p.distanceToSqr(z.c));
                if (d < z.R) { int n = (int) Math.round(60 * Math.pow(1 - d / z.R, 2) * (0.3 + 0.7 * life)); if (n > 0) rad(p, n); }
            }
            return z.left <= 0;
        });
    }

    @Mod.EventBusSubscriber(modid = "zaiagadgets")
    public static final class Events {
        @SubscribeEvent
        public static void tick(TickEvent.ServerTickEvent e) { if (e.phase == TickEvent.Phase.END) tickAll(e.getServer()); }
        @SubscribeEvent
        public static void stop(ServerStoppedEvent e) { ACTIVE.clear(); ZONES.clear(); }
    }
}

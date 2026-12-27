package zaia.season;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.common.world.BiomeModifier;
import net.minecraftforge.registries.ForgeRegistries;
import com.mojang.serialization.Codec;

/**
 * Seasons from the real calendar date of this computer. Static part (snow/colours) = SeasonModifier at world load.
 * Live part (this class) = dry ground, grass, rain, falling leaves around each player.
 */
@Mod("zaiaseason")
public class ZaiaSeason {
    static final DeferredRegister<Codec<? extends BiomeModifier>> MODIFIERS =
            DeferredRegister.create(ForgeRegistries.Keys.BIOME_MODIFIER_SERIALIZERS, "zaiaseason");
    static { MODIFIERS.register("season", () -> SeasonModifier.CODEC); }

    private static final Block[] FLOWERS = {Blocks.DANDELION, Blocks.POPPY, Blocks.AZURE_BLUET, Blocks.OXEYE_DAISY, Blocks.CORNFLOWER};

    public ZaiaSeason() {
        Cfg.load();
        MODIFIERS.register(FMLJavaModLoadingContext.get().getModEventBus());
        MinecraftForge.EVENT_BUS.register(this);
    }

    @SubscribeEvent
    public void onLevelTick(TickEvent.LevelTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.level instanceof ServerLevel sl) || sl.dimension() != Level.OVERWORLD) return;
        long t = sl.getGameTime();
        if (t % 10 != 0) return;
        Season s = Season.now();
        if (s == Season.NONE) return;
        if (t % 20 == 0) weather(sl, s);
        int n = s == Season.AUTUMN ? (Cfg.AUTUMN_LEAVES ? Cfg.LEAF_SAMPLES : 0) : Cfg.SAMPLES;
        for (ServerPlayer p : sl.players()) for (int i = 0; i < n; i++) sample(sl, p, s);
    }

    private void weather(ServerLevel sl, Season s) {
        if (!sl.getGameRules().getBoolean(GameRules.RULE_WEATHER_CYCLE)) return;
        RandomSource r = sl.random;
        boolean wet = (s == Season.RAINY && Cfg.RAINY_GROW) || (s == Season.WINTER && Cfg.WINTER_SNOW);
        if (wet && !sl.isRaining() && r.nextDouble() < (s == Season.RAINY ? Cfg.RAIN_CHANCE : Cfg.SNOW_CHANCE))
            sl.setWeatherParameters(0, 3600 + r.nextInt(6000), true, s == Season.RAINY && r.nextInt(6) == 0);
        if (s == Season.SUMMER && Cfg.SUMMER_DRY && sl.isRaining() && r.nextDouble() < 0.05)
            sl.setWeatherParameters(12000 + r.nextInt(24000), 0, false, false);
    }

    private void sample(ServerLevel sl, ServerPlayer p, Season s) {
        RandomSource r = sl.random;
        int rad = s == Season.AUTUMN ? Math.min(Cfg.RADIUS, 30) : Cfg.RADIUS; // particles only reach 32 blocks
        int x = p.getBlockX() + r.nextInt(rad * 2 + 1) - rad;
        int z = p.getBlockZ() + r.nextInt(rad * 2 + 1) - rad;
        if (!sl.hasChunksAt(x - 6, 0, z - 6, x + 6, 0, z + 6)) return;
        if (s == Season.AUTUMN) { leaf(sl, x, z, r); return; }
        BlockPos pos = new BlockPos(x, sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z) - 1, z);
        BlockState st = sl.getBlockState(pos);
        BlockPos up = pos.above();
        boolean lived = sl.getChunkAt(pos).getInhabitedTime() > 72000; // chunk where players spent >1 h: leave their lawns and paths alone
        if (s != Season.WINTER && st.isAir() == false && sl.getBlockState(up).is(Blocks.SNOW)
                && sl.getBiome(up).value().warmEnoughToRain(up)) { // snow from winter melts once the season is over
            sl.setBlock(up, Blocks.AIR.defaultBlockState(), 3);
            return;
        }
        if (s == Season.SUMMER && Cfg.SUMMER_DRY) {
            if (!lived && st.is(Blocks.GRASS_BLOCK) && sl.canSeeSky(up) && r.nextDouble() < Cfg.DRY_CHANCE && !nearWater(sl, pos)) {
                sl.setBlock(pos, Blocks.COARSE_DIRT.defaultBlockState(), 3);
                DrySpots.get(sl).add(pos);
                if (sl.getBlockState(up).is(Blocks.GRASS)) sl.setBlock(up, Blocks.DEAD_BUSH.defaultBlockState(), 3);
            }
        } else if (s == Season.RAINY && Cfg.RAINY_GROW) {
            if (st.is(Blocks.COARSE_DIRT) && sl.getBlockState(up).isAir() && sl.canSeeSky(up)) {
                // only the spots summer dried: natural or player-made coarse dirt stays
                if (r.nextDouble() < Cfg.GROW_CHANCE && DrySpots.get(sl).remove(pos))
                    sl.setBlock(pos, Blocks.GRASS_BLOCK.defaultBlockState(), 3);
            } else if (!lived && st.is(Blocks.GRASS_BLOCK) && sl.getBlockState(up).isAir() && r.nextDouble() < Cfg.GROW_CHANCE * 0.15) {
                BlockState plant = (r.nextInt(12) == 0 ? FLOWERS[r.nextInt(FLOWERS.length)] : Blocks.GRASS).defaultBlockState();
                if (plant.canSurvive(sl, up)) sl.setBlock(up, plant, 3);
            }
            BlockState cs = sl.getBlockState(up);
            if (cs.getBlock() instanceof CropBlock cb && !cb.isMaxAge(cs) && r.nextBoolean()) cs.randomTick(sl, up, r);
        }
    }

    private void leaf(ServerLevel sl, int x, int z, RandomSource r) {
        int y = sl.getHeight(Heightmap.Types.MOTION_BLOCKING, x, z) - 1;
        BlockState st = sl.getBlockState(new BlockPos(x, y, z));
        if (!(st.getBlock() instanceof LeavesBlock)) return;
        for (int i = 0; i < 12 && sl.getBlockState(new BlockPos(x, y - 1, z)).getBlock() instanceof LeavesBlock; i++) y--; // bottom of the canopy
        if (!sl.getBlockState(new BlockPos(x, y - 1, z)).isAir()) return;
        sl.sendParticles(new BlockParticleOption(ParticleTypes.FALLING_DUST, st), x + 0.2 + r.nextDouble() * 0.6, y - 0.05, z + 0.2 + r.nextDouble() * 0.6, 1, 0.2, 0, 0.2, 0);
    }

    private static boolean nearWater(ServerLevel sl, BlockPos c) {
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos();
        for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) for (int dy = -1; dy <= 1; dy++)
            if (sl.getFluidState(m.set(c.getX() + dx, c.getY() + dy, c.getZ() + dz)).is(FluidTags.WATER)) return true;
        return false;
    }
}

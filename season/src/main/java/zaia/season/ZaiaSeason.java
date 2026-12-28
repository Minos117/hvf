package zaia.season;

import net.minecraft.core.BlockPos;
import net.minecraft.core.particles.BlockParticleOption;
import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.FluidTags;
import net.minecraft.util.RandomSource;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.core.Direction;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.CropBlock;
import net.minecraft.world.level.block.LeavesBlock;
import net.minecraft.world.level.block.SnowLayerBlock;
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
    static final boolean HYDRA = net.minecraftforge.fml.ModList.get() != null && net.minecraftforge.fml.ModList.get().isLoaded("hydraulica");
    static final DeferredRegister<net.minecraft.world.item.Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, "zaiaseason");
    static final net.minecraftforge.registries.RegistryObject<net.minecraft.world.item.Item> SQUEEGEE = ITEMS.register("squeegee", Squeegee::new);
    static { MODIFIERS.register("season", () -> SeasonModifier.CODEC); }

    private static final Block[] FLOWERS = {Blocks.DANDELION, Blocks.POPPY, Blocks.AZURE_BLUET, Blocks.OXEYE_DAISY, Blocks.CORNFLOWER};

    public ZaiaSeason() {
        Cfg.load();
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        MODIFIERS.register(bus);
        ITEMS.register(bus);
        bus.addListener((net.minecraftforge.event.BuildCreativeModeTabContentsEvent ev) -> {
            if (ev.getTabKey() == net.minecraft.world.item.CreativeModeTabs.TOOLS_AND_UTILITIES) ev.accept(SQUEEGEE);
        });
        MinecraftForge.EVENT_BUS.register(this);
        if (!HYDRA) MinecraftForge.EVENT_BUS.register(new Puddles()); // Hydraulica already does finite rain puddles, flooding, evaporation and drains
    }

    @SubscribeEvent
    public void onLevelTick(TickEvent.LevelTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.level instanceof ServerLevel sl) || sl.dimension() != Level.OVERWORLD) return;
        long t = sl.getGameTime();
        if (t % 10 != 0) return;
        Season s = Season.now();
        if (s == Season.NONE) return;
        if (t % 20 == 0) weather(sl, s);
        if (t % 200 == 0) snowRule(sl, s);
        int n = s == Season.AUTUMN ? (Cfg.AUTUMN_LEAVES ? Cfg.LEAF_SAMPLES : 0) : Cfg.SAMPLES;
        for (ServerPlayer p : sl.players()) for (int i = 0; i < n; i++) sample(sl, p, s);
    }

    private static boolean ruleChanged = false;

    /** winter lets snow pile up several layers (vanilla stops at 1); other seasons put the rule back */
    private void snowRule(ServerLevel sl, Season s) {
        if (Cfg.SNOW_HEIGHT <= 1) return;
        var rule = sl.getGameRules().getRule(GameRules.RULE_SNOW_ACCUMULATION_HEIGHT);
        if (s == Season.WINTER && Cfg.WINTER_SNOW) {
            if (rule.get() != Cfg.SNOW_HEIGHT) { rule.set(Cfg.SNOW_HEIGHT, sl.getServer()); ruleChanged = true; }
        } else if (ruleChanged) { rule.set(1, sl.getServer()); ruleChanged = false; }
    }

    private void weather(ServerLevel sl, Season s) {
        if (!sl.getGameRules().getBoolean(GameRules.RULE_WEATHER_CYCLE)) return;
        RandomSource r = sl.random;
        boolean wet = (s == Season.RAINY && Cfg.RAINY_GROW) || (s == Season.WINTER && Cfg.WINTER_SNOW);
        if (wet && !sl.isRaining() && r.nextDouble() < (s == Season.RAINY ? Cfg.RAIN_CHANCE : Cfg.SNOW_CHANCE))
            sl.setWeatherParameters(0, 3600 + r.nextInt(6000), true, s == Season.RAINY && r.nextInt(6) == 0);
        if (s == Season.SUMMER && Cfg.SUMMER_DRY && sl.isRaining() && r.nextDouble() < Cfg.RAIN_CANCEL)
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
        BlockPos snowPos = st.is(Blocks.SNOW) ? pos : up; // 2+ layers block movement, so the height map already points at the snow itself
        boolean lived = sl.getChunkAt(pos).getInhabitedTime() > 72000; // chunk where players spent >1 h: leave their lawns and paths alone
        if (s != Season.WINTER && sl.getBlockState(snowPos).is(Blocks.SNOW)
                && sl.getBiome(snowPos).value().warmEnoughToRain(snowPos)) { // snow from winter melts once the season is over
            sl.setBlock(snowPos, Blocks.AIR.defaultBlockState(), 3);
            return;
        }
        if (s == Season.WINTER && Cfg.AVALANCHE) { slide(sl, snowPos, r); return; }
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

    /** a deep pile of snow on a steep slope slips down: 2 layers move to the lower neighbour, snow puffs, anyone standing there is slowed */
    private void slide(ServerLevel sl, BlockPos up, RandomSource r) {
        if (r.nextDouble() > Cfg.AVALANCHE_CHANCE) return;
        BlockState st = sl.getBlockState(up);
        if (!st.is(Blocks.SNOW) || st.getValue(SnowLayerBlock.LAYERS) < 3) return;
        for (Direction d : Direction.Plane.HORIZONTAL) {
            int nx = up.getX() + d.getStepX(), nz = up.getZ() + d.getStepZ();
            int ny = sl.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, nx, nz); // first free block above the neighbour
            if (ny > up.getY() - 2) continue;                                          // not steep enough
            BlockPos tp = new BlockPos(nx, ny, nz);
            BlockState tg = sl.getBlockState(tp);
            BlockState bel = sl.getBlockState(tp.below()); // a partly filled snow block below is the real heap top
            if (bel.is(Blocks.SNOW) && bel.getValue(SnowLayerBlock.LAYERS) < 8) { tp = tp.below(); tg = bel; }
            if (!tg.isAir() && !tg.is(Blocks.SNOW)) continue;
            int have = tg.is(Blocks.SNOW) ? tg.getValue(SnowLayerBlock.LAYERS) : 0;
            int moved = st.getValue(SnowLayerBlock.LAYERS) >= 6 ? 3 : 2, left = st.getValue(SnowLayerBlock.LAYERS) - moved;
            sl.setBlock(up, left > 0 ? st.setValue(SnowLayerBlock.LAYERS, left) : Blocks.AIR.defaultBlockState(), 3);
            int total = have + moved;
            sl.setBlock(tp, total >= 8 ? Blocks.SNOW_BLOCK.defaultBlockState() : Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, total), 3);
            if (total > 8 && sl.getBlockState(tp.above()).isAir()) // overflow piles on top, so a heap can grow taller than one block
                sl.setBlock(tp.above(), Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, total - 8), 3);
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.SNOWFLAKE, up.getX() + 0.5, up.getY() + 0.6, up.getZ() + 0.5, 12, 0.3, 0.2, 0.3, 0.05);
            sl.sendParticles(net.minecraft.core.particles.ParticleTypes.CLOUD, tp.getX() + 0.5, tp.getY() + 0.4, tp.getZ() + 0.5, 6, 0.3, 0.1, 0.3, 0.02);
            sl.playSound(null, up, SoundEvents.SNOW_BREAK, SoundSource.BLOCKS, 0.8f, 0.7f);
            for (ServerPlayer p : sl.players())
                if (p.blockPosition().distSqr(tp) <= 9) p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 60, 1, true, false, true));
            return;
        }
    }

    private final java.util.Map<java.util.UUID, BlockPos> lastStep = new java.util.HashMap<>();

    /** walking on snow tramples it: the layer gets thinner under your feet and puffs up */
    @SubscribeEvent
    public void onPlayerTick(TickEvent.PlayerTickEvent e) {
        if (!Cfg.FOOTPRINTS || e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % 4 != 0) return;
        if (p.isSpectator() || p.getAbilities().flying || !p.onGround()) return;
        BlockPos feet = p.blockPosition();
        BlockPos prev = lastStep.put(p.getUUID(), feet);
        if (feet.equals(prev)) return;
        ServerLevel sl = p.serverLevel();
        BlockState st = sl.getBlockState(feet);
        if (!st.is(Blocks.SNOW)) return;
        int layers = st.getValue(SnowLayerBlock.LAYERS);
        if (p.getRandom().nextFloat() < 0.75f) sl.setBlock(feet, layers > 1 ? st.setValue(SnowLayerBlock.LAYERS, layers - 1) : Blocks.AIR.defaultBlockState(), 3);
        sl.sendParticles(net.minecraft.core.particles.ParticleTypes.SNOWFLAKE, p.getX(), p.getY() + 0.1, p.getZ(), 4, 0.2, 0.05, 0.2, 0.02);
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

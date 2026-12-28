package zaia.pokeball;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.BlockPos;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.SnowLayerBlock;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.levelgen.Heightmap;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.registries.ForgeRegistries;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.TreeMap;
import java.util.function.Consumer;

/** season / survival self test: one scene per run (env ZAIA_AUTOTEST_SCENE = winter | summer | rainy | autumn). Uses the real mods, not mocks. */
public final class LifeTest {
    static final String SCENE = System.getenv("ZAIA_AUTOTEST_SCENE");
    static int state, t;
    static final TreeMap<Integer, Runnable> plan = new TreeMap<>();
    static int p1, p2; // scratch numbers kept between steps

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        try {
            if (state == 0 && mc.screen instanceof TitleScreen) {
                state = 1;
                AutoTest.say("scene " + SCENE + ": creating test world");
                LevelSettings ls = new LevelSettings("zaia_lifetest", GameType.CREATIVE, false, Difficulty.NORMAL, true, new GameRules(), WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("zaia_lifetest", ls, new WorldOptions(777L, false, false),
                        ra -> ra.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
                return;
            }
            if (state == 1 && mc.player != null && mc.getSingleplayerServer() != null && mc.level != null) { state = 2; t = 0; AutoTest.say("joined world"); }
            if (state != 2) return;
            // the S.P.E.C.I.A.L. point screen of specialvats pauses the single-player server: close it so the world keeps ticking
            if (mc.screen != null && mc.screen.getClass().getName().contains("Special")) mc.setScreen(null);
            t++;
            var server = mc.getSingleplayerServer();
            ServerPlayer sp = server.getPlayerList().getPlayer(mc.player.getUUID());
            if (sp == null) return;
            if (t == 5) build(mc, server, sp);
            if (t % 200 == 0) AutoTest.say("tick " + t + " game time " + server.overworld().getGameTime() + " paused=" + mc.isPaused());
            Runnable r = plan.get(t);
            if (r != null) r.run();
        } catch (Throwable ex) {
            AutoTest.say("ERROR " + ex);
            ex.printStackTrace();
        }
    }

    // ---------------------------------------------------------------- plans
    static void at(int tick, Runnable r) { plan.put(tick, r); }

    static void build(Minecraft mc, MinecraftServer server, ServerPlayer sp) {
        ServerLevel sl = sp.serverLevel();
        switch (SCENE) {
            case "winter" -> winter(mc, server, sp, sl);
            case "summer" -> summer(mc, server, sp, sl);
            case "rainy" -> rainy(mc, server, sp, sl);
            case "dive" -> dive(mc, server, sp, sl);
            case "flood" -> flood(mc, server, sp, sl);
            default -> autumn(mc, server, sp, sl);
        }
    }

    static void common(Minecraft mc, MinecraftServer server, ServerPlayer sp, boolean raining, boolean weatherCycleOff) {
        at(30, () -> server.execute(() -> {
            ServerLevel sl = sp.serverLevel();
            sp.setGameMode(GameType.SURVIVAL);
            sp.getInventory().clearContent();
            sp.getAbilities().flying = false; sp.onUpdateAbilities();
            server.getGameRules().getRule(GameRules.RULE_DAYLIGHT).set(false, server);
            server.getGameRules().getRule(GameRules.RULE_DOMOBSPAWNING).set(false, server);
            if (weatherCycleOff) server.getGameRules().getRule(GameRules.RULE_WEATHER_CYCLE).set(false, server);
            sl.setDayTime(6000);
            if (raining) sl.setWeatherParameters(0, 1000000, true, false); else sl.setWeatherParameters(1000000, 0, false, false);
            put(sp, 0.5, top(sl, 0, 0), 0.5, 0, 12);
        }));
        at(31, () -> mc.options.hideGui = false);
    }

    static void winter(Minecraft mc, MinecraftServer server, ServerPlayer sp, ServerLevel sl0) {
        common(mc, server, sp, true, true);
        at(40, () -> server.execute(() -> {
            ServerLevel sl = sp.serverLevel();
            int n = 0;
            for (int x = -22; x <= 22; x++) for (int z = -22; z <= 22; z++) {
                if (Math.abs(x - 8) <= 3 && Math.abs(z + 12) <= 4) continue; // keep the avalanche slope area bare for now
                BlockPos g = new BlockPos(x, top(sl, x, z), z);
                if (sl.getBlockState(g).isAir() && sl.getBiome(g).value().shouldSnow(sl, g)) {
                    sl.setBlock(g, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, Math.floorMod(x * 7 + z * 13, 3) + 1), 3);
                    n++;
                }
            }
            BlockPos c = new BlockPos(0, top(sl, 0, 0), 0);
            var b = sl.getBiome(c).value();
            AutoTest.say((n > 200 ? "PASS" : "FAIL") + " winter: biome allows snow on " + n + " of 2025 columns; coldEnoughToSnow=" + b.coldEnoughToSnow(c) + " precipitation=" + b.getPrecipitationAt(c) + " base temp=" + b.getBaseTemperature());
            tag(sp).putFloat("thirst", 55f);
        }));
        at(300, () -> server.execute(() -> AutoTest.say("snowAccumulationHeight rule = " + server.getGameRules().getInt(GameRules.RULE_SNOW_ACCUMULATION_HEIGHT) + " (4 expected in winter)")));
        at(290, () -> shot(mc, "w01_snowfall_and_hud"));
        // footprints: walk along z=6 from x=3 to x=17, one block per 5 ticks
        for (int i = 0; i <= 14; i++) {
            final int x = 3 + i;
            at(300 + i * 5, () -> server.execute(() -> { ServerLevel sl = sp.serverLevel(); put(sp, x + 0.5, top(sl, x, 6), 6.5, -90, 0); }));
        }
        at(380, () -> server.execute(() -> {
            ServerLevel sl = sp.serverLevel();
            int trail = 0, ctrl = 0;
            for (int x = 3; x <= 17; x++) { trail += layers(sl, x, 6); ctrl += layers(sl, x, 9); }
            AutoTest.say((trail < ctrl ? "PASS" : "FAIL") + " footprints: snow layers along the walked line = " + trail + ", along an untouched line = " + ctrl);
            put(sp, 19.5, top(sl, 19, 6), 6.5, 90, 42);
        }));
        at(384, () -> mc.options.hideGui = true);
        at(400, () -> shot(mc, "w02_footprints_trail"));
        // torch keeps snow away
        at(410, () -> server.execute(() -> {
            ServerLevel sl = sp.serverLevel();
            for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) {
                BlockPos g = new BlockPos(-10 + dx, top(sl, -10 + dx, 4 + dz), 4 + dz);
                if (sl.getBlockState(g).isAir()) sl.setBlock(g, Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 3), 3);
            }
            sl.setBlock(new BlockPos(-10, top(sl, -10, 4), 4), Blocks.TORCH.defaultBlockState(), 3);
            p1 = near(sl, -10, 4, 2); p2 = near(sl, -10, 4, 5) - p1;
            put(sp, -10.5, top(sl, -10, -2), -2.5, 0, 38);
        }));
        at(420, () -> server.execute(() -> {
            ServerLevel sl = sp.serverLevel();
            for (int i = 0; i < 60; i++) for (int dx = -5; dx <= 5; dx++) for (int dz = -5; dz <= 5; dz++) {
                BlockPos g = new BlockPos(-10 + dx, top(sl, -10 + dx, 4 + dz) - 1, 4 + dz);
                for (BlockPos q : new BlockPos[]{g, g.above()}) { BlockState st = sl.getBlockState(q); if (st.is(Blocks.SNOW)) st.randomTick(sl, q, sl.random); }
            }
            int inner = near(sl, -10, 4, 2), ring = near(sl, -10, 4, 5) - inner;
            AutoTest.say((inner < p1 && ring >= p2 / 2 ? "PASS" : "FAIL") + " torch: snow layers within 2 blocks of the torch " + p1 + " -> " + inner + ", farther ring " + p2 + " -> " + ring);
        }));
        at(440, () -> shot(mc, "w03_torch_clears_snow"));
        // avalanche: a steep pile, the real live code runs around the player
        at(450, () -> server.execute(() -> {
            ServerLevel sl = sp.serverLevel();
            int[] hgt = {9, 6, 3, 0};
            int y0 = top(sl, 8, -12);
            for (int k = 0; k < 4; k++) for (int dz = -3; dz <= 3; dz++) {
                int x = 6 + k * 2;
                for (int h = 0; h < hgt[k]; h++) sl.setBlock(new BlockPos(x, y0 + h, -12 + dz), Blocks.DIRT.defaultBlockState(), 3);
                for (int dx = 0; dx < 2; dx++) {
                    for (int h = 0; h < hgt[k]; h++) sl.setBlock(new BlockPos(x + dx, y0 + h, -12 + dz), Blocks.DIRT.defaultBlockState(), 3);
                    sl.setBlock(new BlockPos(x + dx, y0 + hgt[k], -12 + dz), Blocks.SNOW.defaultBlockState().setValue(SnowLayerBlock.LAYERS, 6), 3);
                }
            }
            p1 = step(sl, y0, 6); p2 = step(sl, y0, 8) + step(sl, y0, 10) + step(sl, y0, 12) + step(sl, y0, 14);
            put(sp, 17.5, y0, -12.5, 90, 14);
        }));
        at(470, () -> mc.options.hideGui = true);
        at(480, () -> shot(mc, "w04a_avalanche_before"));
        at(640, () -> server.execute(() -> {
            ServerLevel sl = sp.serverLevel();
            int y0 = top(sl, 20, -12);
            int hi = step(sl, y0, 6), lo = step(sl, y0, 8) + step(sl, y0, 10) + step(sl, y0, 12) + step(sl, y0, 14);
            int tall = 0;
            for (int x = 8; x <= 15; x++) for (int z = -15; z <= -9; z++) { int h = 0; for (int y = y0 - 1; y <= y0 + 16; y++) { BlockState b = sl.getBlockState(new BlockPos(x, y, z)); if (b.is(Blocks.SNOW_BLOCK)) h += 8; else if (b.is(Blocks.SNOW)) h += b.getValue(SnowLayerBlock.LAYERS); } if (h > tall) tall = h; }
            AutoTest.say("INFO avalanche: tallest snow column on the lower steps = " + tall + " layers (8 = one block)");
            AutoTest.say((hi < p1 && lo >= p2 ? "PASS" : "FAIL") + " avalanche: snow on the top step " + p1 + " -> " + hi + ", on the bottom step " + p2 + " -> " + lo + " (should slide down)");
        }));
        at(650, () -> shot(mc, "w04b_avalanche_after"));
        // Pip-Boy + illness
        at(660, () -> server.execute(() -> {
            put(sp, 0.5, top(sp.serverLevel(), 0, 0), 0.5, 0, 12);
            illness(sp, "infect", "cold"); illness(sp, "infect", "wound");
            tag(sp).putFloat("thirst", 35f);
        }));
        at(720, () -> { mc.options.hideGui = false; openPip(mc); });
        at(760, () -> shot(mc, "w05_pipboy_stat_temp_thirst_illness"));
        at(765, () -> { mc.setScreen(null); });
        at(770, () -> shot(mc, "w05b_hud_cold_illness"));
        // medicines
        at(780, () -> server.execute(() -> {
            for (String k : new String[]{"bandage", "cold_medicine", "charcoal_tablet", "antibiotic", "painkiller", "rehydration_salts"}) {
                var it = ForgeRegistries.ITEMS.getValue(new ResourceLocation("zaiasurvival", k));
                boolean recipe = sp.serverLevel().getRecipeManager().byKey(new ResourceLocation("zaiasurvival", k)).isPresent();
                AutoTest.say((it != null && recipe ? "PASS" : "FAIL") + " medicine " + k + ": item registered=" + (it != null) + ", recipe loaded=" + recipe);
                if (it != null) sp.getInventory().add(new ItemStack(it, 3));
            }
        }));
        at(800, () -> mc.setScreen(new net.minecraft.client.gui.screens.inventory.InventoryScreen(mc.player)));
        at(830, () -> shot(mc, "w06_medicines_in_inventory"));
        at(835, () -> mc.setScreen(null));
        at(840, () -> server.execute(() -> cureTest(sp)));
        at(860, () -> server.execute(() -> drinkTest(sp)));
        at(870, () -> server.execute(() -> roomTest(sp)));
        at(900, () -> finish(sp));
    }

    static void summer(Minecraft mc, MinecraftServer server, ServerPlayer sp, ServerLevel sl0) {
        common(mc, server, sp, true, false);
        at(40, () -> server.execute(() -> {
            ServerLevel sl = sp.serverLevel();
            for (int x = 8; x <= 12; x++) for (int z = 8; z <= 12; z++) {
                int y = top(sl, x, z) - 1;
                sl.setBlock(new BlockPos(x, y, z), Blocks.WATER.defaultBlockState(), 3);
            }
            put(sp, 0.5, top(sl, 0, 0), 0.5, -45, 30);
        }));
        at(100, () -> server.execute(() -> AutoTest.say("summer: raining at start=" + sp.serverLevel().isRaining())));
        at(160, () -> server.execute(() -> AutoTest.say((sp.serverLevel().isRaining() ? "FAIL" : "PASS") + " summer: rain cancelled by the season (raining now=" + sp.serverLevel().isRaining() + ")")));
        at(330, () -> server.execute(() -> {
            ServerLevel sl = sp.serverLevel();
            int nearC = 0, nearAll = 0, farC = 0, farAll = 0;
            for (int x = -14; x <= 14; x++) for (int z = -14; z <= 14; z++) {
                int y = top(sl, x, z) - 1;
                BlockState st = sl.getBlockState(new BlockPos(x, y, z));
                boolean wet = Math.abs(x - 10) <= 5 && Math.abs(z - 10) <= 5;
                if (st.is(Blocks.GRASS_BLOCK) || st.is(Blocks.COARSE_DIRT)) {
                    if (wet) { nearAll++; if (st.is(Blocks.COARSE_DIRT)) nearC++; } else { farAll++; if (st.is(Blocks.COARSE_DIRT)) farC++; }
                }
            }
            AutoTest.say((farC * 20 > farAll && nearC * (double) farAll <= farC * (double) nearAll ? "PASS" : "FAIL") + " summer dry: far from water " + farC + "/" + farAll + " grass dried, within 5 blocks of the pond " + nearC + "/" + nearAll);
            put(sp, 0.5, top(sl, 0, 0) + 14, -9.5, 0, 55);
            sp.setGameMode(GameType.CREATIVE); sp.getAbilities().flying = true; sp.onUpdateAbilities();
        }));
        at(335, () -> mc.options.hideGui = true);
        at(370, () -> shot(mc, "s01_dry_ground_near_pond"));
        // heat: buried lava next to the player
        at(380, () -> server.execute(() -> {
            ServerLevel sl = sp.serverLevel();
            int y = top(sl, -12, 0);
            for (int x = -11; x <= -10; x++) for (int z = -1; z <= 1; z++) sl.setBlock(new BlockPos(x, y - 2, z), Blocks.LAVA.defaultBlockState(), 2);
            sp.setGameMode(GameType.SURVIVAL); sp.getAbilities().flying = false; sp.onUpdateAbilities();
            put(sp, -12.5, y, 0.5, 0, 8);
            tag(sp).putFloat("thirst", 30f);
        }));
        at(384, () -> mc.options.hideGui = false);
        at(520, () -> shot(mc, "s02_heat_hot_warning_low_thirst"));
        at(525, () -> server.execute(() -> {
            float c = tag(sp).getFloat("temp");
            AutoTest.say((c > 38.5f ? "PASS" : "FAIL") + " heat: body temperature next to buried lava = " + c);
            put(sp, -12.5, top(sp.serverLevel(), -12, 0), 0.5, 0, 8);
        }));
        at(540, () -> server.execute(() -> drinkTest(sp)));
        at(570, () -> finish(sp));
    }

    static void rainy(Minecraft mc, MinecraftServer server, ServerPlayer sp, ServerLevel sl0) {
        common(mc, server, sp, true, true);
        at(40, () -> server.execute(() -> {
            ServerLevel sl = sp.serverLevel();
            try {
                Class<?> c = Class.forName("zaia.season.DrySpots");
                var get = c.getDeclaredMethod("get", ServerLevel.class); get.setAccessible(true);
                Object spots = get.invoke(null, sl);
                var add = c.getDeclaredMethod("add", BlockPos.class); add.setAccessible(true);
                for (int x = 4; x <= 12; x++) for (int z = 4; z <= 12; z++) {
                    BlockPos g = new BlockPos(x, top(sl, x, z) - 1, z);
                    sl.setBlock(g, Blocks.COARSE_DIRT.defaultBlockState(), 3);
                    add.invoke(spots, g);
                }
                // an old player path of coarse dirt must NOT turn into grass
                for (int x = -12; x <= -4; x++) sl.setBlock(new BlockPos(x, top(sl, x, 0) - 1, 0), Blocks.COARSE_DIRT.defaultBlockState(), 3);
                // wheat next to water
                int y = top(sl, -8, 8) - 1;
                sl.setBlock(new BlockPos(-8, y, 8), Blocks.WATER.defaultBlockState(), 3);
                for (int x = -9; x <= -7; x++) for (int z = 9; z <= 10; z++) {
                    sl.setBlock(new BlockPos(x, y, z), Blocks.FARMLAND.defaultBlockState(), 3);
                    sl.setBlock(new BlockPos(x, y + 1, z), Blocks.WHEAT.defaultBlockState(), 3);
                }
            } catch (Throwable ex) { AutoTest.say("FAIL rainy setup " + ex); }
            put(sp, 0.5, top(sl, 0, 0), 0.5, 0, 12);
        }));
        at(100, () -> shot(mc, "r00_before_regrowth"));
        at(420, () -> server.execute(() -> {
            ServerLevel sl = sp.serverLevel();
            int grass = 0, coarse = 0, plants = 0;
            for (int x = 4; x <= 12; x++) for (int z = 4; z <= 12; z++) {
                int y = top(sl, x, z);
                BlockState below = sl.getBlockState(new BlockPos(x, y - 1, z));
                if (below.is(Blocks.GRASS_BLOCK)) grass++; else if (below.is(Blocks.COARSE_DIRT)) coarse++;
                BlockState up = sl.getBlockState(new BlockPos(x, y, z));
                if (!up.isAir()) plants++;
            }
            int path = 0;
            for (int x = -12; x <= -4; x++) if (sl.getBlockState(new BlockPos(x, top(sl, x, 0) - 1, 0)).is(Blocks.COARSE_DIRT)) path++;
            var wheat = sl.getBlockState(new BlockPos(-8, top(sl, -9, 9), 9));
            AutoTest.say((grass > 60 ? "PASS" : "FAIL") + " rainy regrowth: dried patch now grass " + grass + " / coarse " + coarse + " (81 blocks), grass plants and flowers on it " + plants);
            AutoTest.say((path == 9 ? "PASS" : "FAIL") + " rainy: untouched coarse-dirt path stayed " + path + "/9");
            AutoTest.say("INFO wheat block now: " + wheat);
            put(sp, 0.5, top(sl, 0, 0) + 12, -6.5, 0, 50);
            sp.setGameMode(GameType.CREATIVE); sp.getAbilities().flying = true; sp.onUpdateAbilities();
        }));
        at(425, () -> mc.options.hideGui = true);
        at(460, () -> shot(mc, "r01_grass_regrown_path_kept"));
        at(470, () -> server.execute(() -> {
            ServerLevel sl = sp.serverLevel();
            put(sp, -8.5, top(sl, -8, 6) + 4, 5.5, 0, 40);
        }));
        at(500, () -> shot(mc, "r02_crops_in_rain"));
        at(510, () -> finish(sp));
    }

    static ItemStack zs(String k) { return new ItemStack(ForgeRegistries.ITEMS.getValue(new ResourceLocation("zaiasurvival", k))); }

    static void dive(Minecraft mc, MinecraftServer server, ServerPlayer sp, ServerLevel sl0) {
        common(mc, server, sp, false, true);
        at(40, () -> server.execute(() -> {
            ServerLevel sl = sp.serverLevel();
            int y0 = top(sl, 40, 40);
            p1 = y0;
            for (int y = y0; y <= y0 + 46; y++) for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) {
                boolean wall = Math.abs(dx) == 2 || Math.abs(dz) == 2;
                sl.setBlock(new BlockPos(40 + dx, y, 40 + dz), wall ? Blocks.GLASS.defaultBlockState() : Blocks.WATER.defaultBlockState(), 2);
            }
            sp.getInventory().setItem(0, zs("depth_gauge"));
            sp.setHealth(20f);
            put(sp, 40.5, y0 + 1, 40.5, 0, 20);
        }));
        at(60, () -> server.execute(() -> { sp.setHealth(20f); p2 = 0; }));
        at(140, () -> server.execute(() -> {
            AutoTest.say((sp.getHealth() < 20f ? "PASS" : "FAIL") + " pressure: no gear, 4 s at the bottom, health 20 -> " + sp.getHealth());
            p2 = (int) (20 - sp.getHealth());
        }));
        at(141, () -> shot(mc, "d01_deep_no_gear_gauge"));
        at(150, () -> server.execute(() -> {
            sp.getInventory().armor.set(3, zs("diving_helmet")); sp.getInventory().armor.set(2, zs("pressure_suit"));
            sp.setHealth(20f); sp.setAirSupply(300);
            put(sp, 40.5, p1 + 1, 40.5, 0, 20);
        }));
        at(230, () -> server.execute(() -> {
            int lost = (int) (20 - sp.getHealth());
            AutoTest.say((lost < p2 ? "PASS" : "FAIL") + " pressure suit + helmet: health lost " + lost + " versus " + p2 + " without gear; air " + sp.getAirSupply() + "/300");
        }));
        at(231, () -> shot(mc, "d02_deep_with_gear"));
        at(240, () -> server.execute(() -> {
            sp.getInventory().armor.set(3, ItemStack.EMPTY); sp.getInventory().armor.set(2, ItemStack.EMPTY);
            sp.setHealth(20f); sp.setAirSupply(300);
            put(sp, 40.5, p1 + 1, 40.5, 0, 20);
        }));
        at(300, () -> server.execute(() -> { sp.setHealth(20f); sp.setAirSupply(300); put(sp, 40.5, p1 + 42, 40.5, 0, 10); }));
        at(380, () -> server.execute(() -> AutoTest.say((has(sp, "bends") ? "PASS" : "FAIL") + " bends: surfaced from about 44 blocks in a few seconds, decompression sickness = " + has(sp, "bends"))));
        at(381, () -> { mc.options.hideGui = false; shot(mc, "d03_decompression_sickness_icon"); });
        at(390, () -> server.execute(() -> {
            var it = ForgeRegistries.ITEMS.getValue(new ResourceLocation("zaiasurvival", "decompression_tablet"));
            it.finishUsingItem(new ItemStack(it), sp.serverLevel(), sp);
            AutoTest.say((!has(sp, "bends") ? "PASS" : "FAIL") + " decompression tablet cures it");
        }));
        at(420, () -> finish(sp));
    }

    static int wet(ServerLevel sl, int cx, int cz) {
        int n = 0;
        for (int x = cx - 4; x <= cx + 4; x++) for (int z = cz - 4; z <= cz + 4; z++) for (int y = p1 - 3; y <= p1 + 6; y++)
            if (sl.getBlockState(new BlockPos(x, y, z)).is(Blocks.WATER)) n++;
        return n;
    }

    static void flood(Minecraft mc, MinecraftServer server, ServerPlayer sp, ServerLevel sl0) {
        common(mc, server, sp, true, true);
        // three hollows 3x3 and 2 deep: A stone floor, B stone floor + iron bars drain, C dirt floor
        at(40, () -> server.execute(() -> {
            ServerLevel sl = sp.serverLevel();
            int g = top(sl, 0, 30) - 1; // ground block y
            p1 = g;
            int[] cx = {-12, 0, 12};
            for (int k = 0; k < 3; k++) {
                for (int dx = -1; dx <= 1; dx++) for (int dz = -1; dz <= 1; dz++) {
                    sl.setBlock(new BlockPos(cx[k] + dx, g, 30 + dz), Blocks.AIR.defaultBlockState(), 3);
                    sl.setBlock(new BlockPos(cx[k] + dx, g - 1, 30 + dz), k == 2 ? Blocks.DIRT.defaultBlockState() : Blocks.STONE.defaultBlockState(), 3);
                }
                // ring of ground around keeps the rim at g+1 height surface
            }
            sl.setBlock(new BlockPos(0 + 2, g, 30), Blocks.IRON_BARS.defaultBlockState(), 3);
            put(sp, 0.5, g + 1, 20.5, 0, 12);
            sp.setGameMode(GameType.CREATIVE); sp.getAbilities().flying = true; sp.onUpdateAbilities();
            AutoTest.say("hollows built, ground y=" + g + ", raining=" + sl.isRaining());
        }));
        at(45, () -> mc.options.hideGui = true);
        for (int k = 50; k < 300; k += 40) at(k, () -> server.execute(() -> sp.serverLevel().setWeatherParameters(0, 1000000, true, false)));
        at(60, () -> shot(mc, "f01_dry_hollows"));
        at(300, () -> server.execute(() -> {
            ServerLevel sl = sp.serverLevel();
            int a = wet(sl, -12, 30), b = wet(sl, 0, 30), c = wet(sl, 12, 30);
            AutoTest.say((a >= 9 ? "PASS" : "FAIL") + " puddles: stone hollow A holds " + a + " water blocks while raining (B=" + b + ", C=" + c + ")");
            AutoTest.say((a > 9 ? "PASS" : "FAIL") + " flood: A rose over the rim, " + a + " blocks (a one-deep hollow alone holds 9)");
            put(sp, 0.5, p1 + 14, 12.5, 0, 55);
            sl.setWeatherParameters(1000000, 0, false, false);
        }));
        at(305, () -> shot(mc, "f02_puddles_and_flood"));
        at(500, () -> server.execute(() -> {
            ServerLevel sl = sp.serverLevel();
            int a = wet(sl, -12, 30), b = wet(sl, 0, 30), c = wet(sl, 12, 30);
            try {
                BlockPos hp = new BlockPos(-12, p1, 30);
                AutoTest.say("diag raining=" + sl.isRaining() + " precip=" + sl.getBiome(hp).value().getPrecipitationAt(hp) + " sky=" + sl.canSeeSky(hp)
                    + " surfY=" + sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, -12, 30) + " g=" + p1
                    + " below=" + sl.getBlockState(hp.below()) + " hasChunks=" + sl.hasChunksAt(hp, hp)
                    + " nb=" + sl.getHeight(net.minecraft.world.level.levelgen.Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, -11, 30));
                Class<?> pc = Class.forName("zaia.season.Puddles"), cc = Class.forName("zaia.season.Cfg");
                var f = cc.getDeclaredField("PUDDLES"); f.setAccessible(true);
                var g2 = cc.getDeclaredField("PUDDLE_SAMPLES"); g2.setAccessible(true);
                AutoTest.say("diag Cfg.PUDDLES=" + f.get(null) + " samples=" + g2.get(null));
            } catch (Throwable ex) { AutoTest.say("diag err " + ex); }
            AutoTest.say("after the rain stopped: A=" + a + " B=" + b + " C=" + c);
            AutoTest.say((b < a ? "PASS" : "FAIL") + " drain: hollow B with iron bars holds " + b + " (less than A=" + a + ")");
            AutoTest.say((c < a ? "PASS" : "FAIL") + " soil: hollow C with dirt floor holds " + c + " (soaks in, less than A)");
        }));
        at(520, () -> shot(mc, "f03_after_rain_drained"));
        // rain stops: stone puddle evaporates slowly, squeegee clears it
        at(530, () -> server.execute(() -> {
            ServerLevel sl = sp.serverLevel();
            sl.setWeatherParameters(1000000, 0, false, false);
            try {
                var item = ForgeRegistries.ITEMS.getValue(new ResourceLocation("zaiaseason", "squeegee"));
                boolean rec = sl.getRecipeManager().byKey(new ResourceLocation("zaiaseason", "squeegee")).isPresent();
                AutoTest.say((item != null && rec ? "PASS" : "FAIL") + " squeegee item registered=" + (item != null) + ", recipe=" + rec);
                sp.setGameMode(GameType.SURVIVAL);
                ItemStack sq = new ItemStack(item);
                sp.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, sq);
                int before = wet(sl, -12, 30);
                put(sp, -12.5, p1 + 3, 27.5, 0, 60);
                var hit = new net.minecraft.world.phys.BlockHitResult(new net.minecraft.world.phys.Vec3(-12.5, p1 - 0.5, 30.5), net.minecraft.core.Direction.UP, new BlockPos(-12, p1 - 1, 30), false);
                sp.gameMode.useItem(sp, sl, sq, net.minecraft.world.InteractionHand.MAIN_HAND);
                int after = wet(sl, -12, 30);
                AutoTest.say("squeegee right-click: water " + before + " -> " + after + " (needs the cursor on the water; server call has no raytrace, see next line)");
            } catch (Throwable ex) { AutoTest.say("FAIL squeegee " + ex); }
        }));
        at(560, () -> finish(sp));
    }

    static void autumn(Minecraft mc, MinecraftServer server, ServerPlayer sp, ServerLevel sl0) {
        common(mc, server, sp, false, true);
        at(40, () -> server.execute(() -> {
            ServerLevel sl = sp.serverLevel();
            int[][] trees = {{6, 8}, {-5, 10}, {1, 14}, {12, 12}};
            for (int[] tr : trees) {
                int y = top(sl, tr[0], tr[1]);
                for (int h = 0; h < 5; h++) sl.setBlock(new BlockPos(tr[0], y + h, tr[1]), Blocks.OAK_LOG.defaultBlockState(), 3);
                for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int dy = 3; dy <= 6; dy++) {
                    if (Math.abs(dx) + Math.abs(dz) + (dy - 4 > 0 ? dy - 4 : 0) > 3 || (dx == 0 && dz == 0 && dy < 5)) continue;
                    BlockPos q = new BlockPos(tr[0] + dx, y + dy, tr[1] + dz);
                    if (sl.getBlockState(q).isAir()) sl.setBlock(q, Blocks.OAK_LEAVES.defaultBlockState().setValue(net.minecraft.world.level.block.LeavesBlock.PERSISTENT, true), 3);
                }
            }
            put(sp, 0.5, top(sl, 0, 0), 1.5, 0, 8);
        }));
        at(30 + 200, () -> shot(mc, "a01_orange_leaves_falling_1"));
        at(30 + 230, () -> shot(mc, "a02_orange_leaves_falling_2"));
        at(300, () -> finish(sp));
    }

    // ---------------------------------------------------------------- helpers
    static net.minecraft.nbt.CompoundTag tag(ServerPlayer sp) {
        var d = sp.getPersistentData();
        if (!d.contains("zaiaSurv")) { var c = new net.minecraft.nbt.CompoundTag(); c.putFloat("temp", 37f); c.putFloat("thirst", 80f); d.put("zaiaSurv", c); }
        return d.getCompound("zaiaSurv");
    }

    static int top(ServerLevel l, int x, int z) { return l.getHeight(Heightmap.Types.MOTION_BLOCKING_NO_LEAVES, x, z); }

    static void put(ServerPlayer sp, double x, double y, double z, float yaw, float pitch) { sp.connection.teleport(x, y, z, yaw, pitch); }

    static int layers(ServerLevel l, int x, int z) {
        int s = 0;
        for (int dy = -1; dy <= 1; dy++) {
            BlockState st = l.getBlockState(new BlockPos(x, top(l, x, z) + dy, z));
            if (st.is(Blocks.SNOW)) s += st.getValue(SnowLayerBlock.LAYERS);
        }
        return s;
    }

    static int near(ServerLevel l, int cx, int cz, int r) {
        int s = 0;
        for (int x = cx - r; x <= cx + r; x++) for (int z = cz - r; z <= cz + r; z++) s += layers(l, x, z);
        return s;
    }

    static int pile(ServerLevel l, int y0) {
        int s = 0;
        for (int x = 4; x <= 16; x++) for (int z = -16; z <= -8; z++)
            for (int y = y0 - 1; y <= y0 + 16; y++) {
                BlockState st = l.getBlockState(new BlockPos(x, y, z));
                if (st.is(Blocks.SNOW)) s += st.getValue(SnowLayerBlock.LAYERS); else if (st.is(Blocks.SNOW_BLOCK)) s += 8;
            }
        return s;
    }

    static int step(ServerLevel l, int y0, int x0) {
        int s = 0;
        for (int x = x0; x <= x0 + 1; x++) for (int z = -15; z <= -9; z++)
            for (int y = y0 - 1; y <= y0 + 16; y++) {
                BlockState st = l.getBlockState(new BlockPos(x, y, z));
                if (st.is(Blocks.SNOW)) s += st.getValue(SnowLayerBlock.LAYERS); else if (st.is(Blocks.SNOW_BLOCK)) s += 8;
            }
        return s;
    }

    static void illness(ServerPlayer sp, String fn, String id) {
        try { Class.forName("zaia.survival.Illness").getMethod(fn, ServerPlayer.class, String.class).invoke(null, sp, id); }
        catch (Throwable ex) { AutoTest.say("FAIL illness " + fn + " " + id + ": " + ex); }
    }

    static boolean has(ServerPlayer sp, String id) {
        try { return (boolean) Class.forName("zaia.survival.Illness").getMethod("has", ServerPlayer.class, String.class).invoke(null, sp, id); }
        catch (Throwable ex) { return false; }
    }

    static void cureTest(ServerPlayer sp) {
        String[][] cases = {{"bandage", "wound"}, {"cold_medicine", "cold"}, {"charcoal_tablet", "poison"}, {"antibiotic", "infection"}, {"painkiller", "pain"}, {"rehydration_salts", "heat"}};
        for (String[] c : cases) {
            illness(sp, "infect", c[1]);
            boolean before = has(sp, c[1]);
            var it = ForgeRegistries.ITEMS.getValue(new ResourceLocation("zaiasurvival", c[0]));
            ItemStack st = new ItemStack(it);
            it.finishUsingItem(st, sp.serverLevel(), sp);
            boolean after = has(sp, c[1]);
            AutoTest.say((before && !after ? "PASS" : "FAIL") + " cure: " + c[0] + " vs " + c[1] + ": sick before=" + before + ", after=" + after);
        }
        illness(sp, "infect", "wound");
        var band = ForgeRegistries.ITEMS.getValue(new ResourceLocation("zaiasurvival", "painkiller"));
        ItemStack st = new ItemStack(band);
        band.finishUsingItem(st, sp.serverLevel(), sp);
        AutoTest.say((has(sp, "wound") && st.getCount() == 1 ? "PASS" : "FAIL") + " cure: wrong medicine (painkiller on a wound) does nothing and is not used up");
        illness(sp, "cure", "wound");
    }

    static float ambient(ServerPlayer sp) throws Exception {
        var m = Class.forName("zaia.survival.Climate").getDeclaredMethod("ambient", ServerPlayer.class);
        m.setAccessible(true);
        return (float) m.invoke(null, sp);
    }

    static void roomTest(ServerPlayer sp) {
        try {
            ServerLevel sl = sp.serverLevel();
            int bx = 30, bz = 30, y = top(sl, bx, bz);
            for (int dx = -3; dx <= 3; dx++) for (int dz = -3; dz <= 3; dz++) for (int dy = 0; dy <= 4; dy++) {
                boolean wall = Math.abs(dx) == 3 || Math.abs(dz) == 3 || dy == 4;
                sl.setBlock(new BlockPos(bx + dx, y + dy, bz + dz), wall ? Blocks.OAK_PLANKS.defaultBlockState() : Blocks.AIR.defaultBlockState(), 3);
            }
            put(sp, bx + 0.5, y, bz + 0.5, 0, 0);
            float cold = ambient(sp);
            sl.setBlock(new BlockPos(bx + 2, y, bz), Blocks.FURNACE.defaultBlockState().setValue(net.minecraft.world.level.block.AbstractFurnaceBlock.LIT, true), 3);
            float furnace = ambient(sp);
            sl.setBlock(new BlockPos(bx - 2, y, bz), Blocks.CAMPFIRE.defaultBlockState(), 3);
            float both = ambient(sp);
            AutoTest.say((furnace > cold + 3 && both > furnace + 3 ? "PASS" : "FAIL") + " room warmth: roofed room " + cold + " C, + lit furnace " + furnace + " C, + campfire " + both + " C");
        } catch (Throwable ex) { AutoTest.say("FAIL room test " + ex); }
    }

    static void drinkTest(ServerPlayer sp) {
        try {
            ServerLevel sl = sp.serverLevel();
            int y = top(sl, -20, -20);
            BlockPos w = new BlockPos(-20, y - 1, -20);
            sl.setBlock(w, Blocks.WATER.defaultBlockState(), 3);
            sp.getInventory().clearContent();
            tag(sp).putFloat("thirst", 30f);
            put(sp, -20.5, y, -18.5, 180, 60);
            var m = Class.forName("zaia.survival.Body").getDeclaredMethod("drink", ServerPlayer.class, BlockPos.class);
            m.setAccessible(true);
            float before = tag(sp).getFloat("thirst");
            m.invoke(null, sp, w);
            float after = tag(sp).getFloat("thirst");
            AutoTest.say((after > before ? "PASS" : "FAIL") + " drinking from a water block: thirst " + before + " -> " + after);
        } catch (Throwable ex) { AutoTest.say("FAIL drink test " + ex); }
    }

    static void openPip(Minecraft mc) {
        try {
            mc.setScreen((net.minecraft.client.gui.screens.Screen) Class.forName("zaia.pipboy.PipStatScreen").getConstructor().newInstance());
        } catch (Throwable ex) { AutoTest.say("FAIL open Pip-Boy: " + ex); }
    }

    static void finish(ServerPlayer sp) {
        try {
            AutoTest.say("scene " + SCENE + " done");
            Files.write(FMLPaths.GAMEDIR.get().resolve("zaia_autotest.txt"), AutoTest.log, StandardCharsets.UTF_8);
        } catch (Exception ex) { ex.printStackTrace(); }
        Runtime.getRuntime().halt(0);
    }

    static void shot(Minecraft mc, String name) {
        Consumer<net.minecraft.network.chat.Component> cb = c -> AutoTest.say("screenshot " + name);
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), cb);
    }

    private LifeTest() { }
}

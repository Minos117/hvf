package zaia.pokeball;

import net.minecraft.client.Minecraft;
import net.minecraft.client.Screenshot;
import net.minecraft.client.gui.screens.TitleScreen;
import net.minecraft.core.registries.Registries;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.Difficulty;
import net.minecraft.world.level.GameRules;
import net.minecraft.world.level.GameType;
import net.minecraft.world.level.LevelSettings;
import net.minecraft.world.level.WorldDataConfiguration;
import net.minecraft.world.level.levelgen.WorldOptions;
import net.minecraft.world.level.levelgen.presets.WorldPresets;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.function.Consumer;

/** drives the self test from the client: makes a flat creative world, runs the server checks, takes screenshots, quits */
public final class AutoTestClient {
    static int state, t;

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        try {
            if (state == 0 && mc.screen instanceof TitleScreen) {
                state = 1;
                AutoTest.say("creating test world");
                GameRules rules = new GameRules();
                LevelSettings ls = new LevelSettings("zaia_autotest", GameType.CREATIVE, false, Difficulty.EASY, true, rules, WorldDataConfiguration.DEFAULT);
                mc.createWorldOpenFlows().createFreshLevel("zaia_autotest", ls, new WorldOptions(12345L, false, false),
                        ra -> ra.registryOrThrow(Registries.WORLD_PRESET).getHolderOrThrow(WorldPresets.FLAT).value().createWorldDimensions());
                return;
            }
            if (state == 1 && mc.player != null && mc.getSingleplayerServer() != null && mc.level != null) { state = 2; t = 0; AutoTest.say("joined world"); }
            if (state != 2) return;
            t++;
            if (mc.screen != null && !(mc.screen instanceof net.minecraft.client.gui.screens.inventory.AbstractContainerScreen) && !(mc.screen instanceof net.minecraft.client.gui.screens.ReceivingLevelScreen) && !mc.screen.getClass().getName().equals("zaia.pipboy.RecipeScreen")) {
                if (t % 20 == 0) AutoTest.say("closed screen that pauses the game: " + mc.screen.getClass().getSimpleName());
                mc.setScreen(null);
            }
            var server = mc.getSingleplayerServer();
            ServerPlayer sp = server.getPlayerList().getPlayer(mc.player.getUUID());
            if (sp == null) return;
            switch (t) {
                case 40 -> { mc.options.hideGui = true; server.execute(() -> { sp.getAbilities().flying = true; sp.onUpdateAbilities(); AutoTest.setup(sp); }); }
                case 60 -> server.execute(() -> AutoTest.spawnWither(sp));
                case 64 -> server.execute(() -> AutoTest.throwBall(sp, false));
                case 180 -> server.execute(() -> AutoTest.checkBoss(sp, "after normal Poke Ball"));
                case 186 -> server.execute(() -> AutoTest.throwBall(sp, true));
                case 590 -> server.execute(() -> AutoTest.checkBoss(sp, "after Master Ball"));
                case 200 -> look(server, sp, AutoTest.origin.getX() + 1.5, AutoTest.origin.getY() + 9, AutoTest.origin.getZ() - 5, AutoTest.origin.getX() + 1.5, AutoTest.origin.getY(), AutoTest.origin.getZ() + 6);
                case 280 -> shot(mc, "01_overview");
                case 596 -> { var b = AutoTest.stations[2]; if (b != null) look(server, sp, b.getX() + 1.7, b.getY() + 2.2, b.getZ() + 1.4, b.getX() + 0.4, b.getY() + 1.45, b.getZ() + 0.4); }
                case 626 -> shot(mc, "10_closeup_pillar");
                case 640 -> server.execute(() -> { var a = AutoTest.ally != null ? AutoTest.ally.position() : net.minecraft.world.phys.Vec3.atCenterOf(AutoTest.origin); look(server, sp, a.x + 4, a.y + 3, a.z - 4, a.x, a.y + 0.5, a.z); });
                case 700 -> shot(mc, "06_ally_fight");
                case 705 -> { var b = AutoTest.stations[2]; if (b != null) look(server, sp, b.getX() + 2.6, b.getY() + 1.5, b.getZ() + 2.6, b.getX() + 1.3, b.getY() + 0.3, b.getZ() + 1.2); }
                case 735 -> shot(mc, "11_closeup_rocks");
                case 742 -> stationView(server, sp, 0);
                case 760 -> { mc.options.hideGui = false; server.execute(() -> AutoTest.openGui(sp, 0)); }
                case 800 -> shot(mc, "07_gui_logging");
                case 805 -> { if (mc.player != null) mc.player.closeContainer(); stationView(server, sp, 2); }
                case 815 -> server.execute(() -> AutoTest.openGui(sp, 2));
                case 850 -> shot(mc, "08_gui_ore");
                case 855 -> { if (mc.player != null) mc.player.closeContainer(); stationView(server, sp, 3); }
                case 865 -> server.execute(() -> AutoTest.openGui(sp, 3));
                case 900 -> shot(mc, "09_gui_farm");
                case 910 -> { if (mc.player != null) mc.player.closeContainer(); }
                case 920 -> server.execute(() -> { if (AutoTest.ally != null) { var a = AutoTest.ally.position(); look(server, sp, a.x + 3, a.y + 2, a.z - 3, a.x, a.y + 1, a.z); } });
                case 940 -> server.execute(() -> AutoTest.openAlly(sp));
                case 980 -> shot(mc, "12_ally_panel");
                case 990 -> { if (mc.player != null) mc.player.closeContainer(); mc.options.hideGui = true; }
                case 1000 -> server.execute(() -> AutoTest.otherSetup(sp));
                case 1050 -> server.execute(() -> AutoTest.bombSetup(sp));
                case 1030 -> { var b = AutoTest.inf; if (b != null) look(server, sp, b.getX() + 9, b.getY() + 6, b.getZ() - 6, b.getX() + 1.5, b.getY() + 2.5, b.getZ() + 2); }
                case 1080 -> shot(mc, "13_infinity_generator_and_melter");
                case 1090 -> { var b = AutoTest.inf; if (b != null) look(server, sp, b.getX() - 4.5, b.getY() + 2.6, b.getZ() + 4.5, b.getX() - 0.2, b.getY() + 1.4, b.getZ() + 2); }
                case 1130 -> shot(mc, "14_infinity_generator_close");
                case 1140 -> { var b = AutoTest.drone; if (b != null) look(server, sp, b.getX() + 2.2, b.getY() + 1.6, b.getZ() + 2.2, b.getX() + 0.5, b.getY() + 0.3, b.getZ() + 0.5); }
                case 1180 -> shot(mc, "15_drone");
                case 1190 -> look(server, sp, AutoTest.origin.getX() - 21, AutoTest.origin.getY() + 2.5, AutoTest.origin.getZ() - 25.5, AutoTest.origin.getX() - 21, AutoTest.origin.getY() + 1, AutoTest.origin.getZ() - 20.5);
                case 1230 -> shot(mc, "16_sentry_mount");
                case 1236 -> server.execute(() -> AutoTest.survivalStart(sp));
                case 1256 -> server.execute(() -> AutoTest.survivalEnd(sp));
                case 1260 -> server.execute(() -> AutoTest.allyResult(sp));
                case 1265 -> server.execute(() -> AutoTest.openAlly(sp));
                case 1275 -> server.execute(() -> AutoTest.recall(sp));
                case 1290 -> server.execute(() -> AutoTest.recallCheck(sp));
                case 1300 -> server.execute(() -> AutoTest.results(sp, 1300 - 40));
                case 1305 -> { mc.options.hideGui = false; server.execute(() -> AutoTest.openGunAlly(sp)); }
                case 1330 -> shot(mc, "17_gun_ally_panel");
                case 1335 -> { if (mc.player != null) mc.player.closeContainer(); try {
                        Class<?> rs = Class.forName("zaia.pipboy.RecipeScreen");
                        AutoTest.say("VATS recipes: " + rs.getMethod("debug", String.class).invoke(null, "glock"));
                        mc.setScreen((net.minecraft.client.gui.screens.Screen) rs.getMethod("search", String.class).invoke(null, "glock"));
                    } catch (Throwable ex) { AutoTest.say("FAIL VATS recipe screen: " + ex); } }
                case 1360 -> shot(mc, "18_vats_recipes_glock");
                case 1365 -> { mc.setScreen(null); mc.options.hideGui = true; var o = AutoTest.origin; look(server, sp, o.getX() + 10, o.getY() + 6, o.getZ() + 80, o.getX(), o.getY() + 2, o.getZ() + 90); }
                case 1420 -> server.execute(() -> AutoTest.atomicTerrain(sp));
                case 1500 -> server.execute(() -> AutoTest.atomicPlace(sp));
                case 1520 -> { var b = AutoTest.atomTop; if (b != null) look(server, sp, b.getX() + 9, b.getY() + 4, b.getZ() - 9, b.getX() + 1, b.getY() + 2, b.getZ() + 1); }
                case 1560 -> shot(mc, "19_atomic_model");
                case 1565 -> { var b = AutoTest.atomTop; if (b != null) look(server, sp, b.getX() + 5, b.getY() + 3, b.getZ() + 5, b.getX() + 1, b.getY() + 1.5, b.getZ() + 1); }
                case 1590 -> shot(mc, "19b_atomic_model_other_side");
                case 1600 -> { var b = AutoTest.atomTop; if (b != null) look(server, sp, b.getX() + 4, b.getY() + 0.5, b.getZ() + 4, b.getX() + 1, b.getY() + 3.2, b.getZ() + 1); }
                case 1625 -> shot(mc, "19c_atomic_top_low");
                case 1630 -> { var b = AutoTest.atomTop; if (b != null) look(server, sp, b.getX() + 2.5, b.getY() + 6, b.getZ() + 2.5, b.getX() + 1, b.getY() + 3.5, b.getZ() + 1); }
                case 1655 -> shot(mc, "19d_atomic_top_down");
                case 1660 -> { var b = AutoTest.atomTop; if (b != null) look(server, sp, b.getX() + 3.2, b.getY() + 2.4, b.getZ() + 3.2, b.getX() + 1, b.getY() + 2.4, b.getZ() + 1); }
                case 1685 -> shot(mc, "19e_atomic_logo");
                case 1720 -> { mc.options.hideGui = false; server.execute(() -> AutoTest.atomicOpen(sp)); }
                case 1760 -> shot(mc, "20_atomic_gui");
                case 1762 -> server.execute(() -> AutoTest.atomicButton(sp, 21));
                case 1764 -> server.execute(() -> AutoTest.atomicButton(sp, 20));
                case 1765 -> server.execute(() -> AutoTest.atomicButton(sp, 0));
                case 1770 -> server.execute(() -> AutoTest.atomicButton(sp, 10));
                case 1790 -> shot(mc, "21_atomic_gui_armed");
                case 1800 -> { if (mc.player != null) mc.player.closeContainer(); mc.options.hideGui = true; var b = AutoTest.atomTop; if (b != null) look(server, sp, b.getX() - 38, b.getY() + 30, b.getZ() - 38, b.getX() + 1, b.getY() + 6, b.getZ() + 1); }
                case 1930 -> shot(mc, "21b_atomic_before_boom");
                case 1990 -> shot(mc, "22_atomic_boom_start");
                case 2080 -> shot(mc, "23_atomic_shockwave");
                case 2320 -> shot(mc, "24_atomic_aftermath");
                case 2330 -> { var b = AutoTest.atomTop; if (b != null) look(server, sp, b.getX() + 26, b.getY() + 22, b.getZ() + 26, b.getX() + 1, b.getY() - 14, b.getZ() + 1); }
                case 2370 -> shot(mc, "25_atomic_crater");
                case 2380 -> server.execute(() -> AutoTest.atomicResults(sp));
                case 2420 -> { AutoTest.say("done, quitting"); Runtime.getRuntime().halt(0); }
                default -> {
                    for (int i = 0; i < 4; i++) {
                        int s0 = 300 + i * 80;
                        if (t == s0 && AutoTest.stations[i] != null) {
                            stationView(server, sp, i);
                        }
                        if (t == s0 + 50) shot(mc, String.format("%02d_station_%s", 2 + i, Kind.values()[i].name().toLowerCase()));
                    }
                }
            }
        } catch (Throwable ex) {
            AutoTest.say("ERROR " + ex);
            ex.printStackTrace();
        }
    }

    static void stationView(net.minecraft.server.MinecraftServer server, ServerPlayer sp, int i) {
        var b = AutoTest.stations[i];
        if (b != null) look(server, sp, b.getX() + 4.2, b.getY() + 3.2, b.getZ() - 1.2, b.getX() + 1.0, b.getY() + 0.4, b.getZ() + 1.5);
    }

    static void look(net.minecraft.server.MinecraftServer server, ServerPlayer sp, double x, double y, double z, double tx, double ty, double tz) {
        double dx = tx - x, dy = ty - y, dz = tz - z;
        float yaw = (float) Math.toDegrees(Math.atan2(-dx, dz));
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, Math.sqrt(dx * dx + dz * dz)));
        server.execute(() -> { sp.getAbilities().flying = true; sp.onUpdateAbilities(); sp.connection.teleport(x, y, z, yaw, pitch); });
    }

    static void shot(Minecraft mc, String name) {
        Consumer<net.minecraft.network.chat.Component> cb = c -> AutoTest.say("screenshot " + name);
        Screenshot.grab(mc.gameDirectory, name + ".png", mc.getMainRenderTarget(), cb);
    }

    private AutoTestClient() { }
}

package zaia.pokeball;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.loading.FMLEnvironment;
import net.minecraftforge.fml.loading.FMLPaths;
import net.minecraftforge.network.NetworkHooks;

import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.ArrayList;
import java.util.List;

/** In-game self test, only when the ZAIA_AUTOTEST environment variable is set (used by the GitHub test run). */
public final class AutoTest {
    static final List<String> log = java.util.Collections.synchronizedList(new ArrayList<>());
    static BlockPos origin;
    static final BlockPos[] stations = new BlockPos[4];
    static Entity ally, enemy, wither;
    static int lifeStart;

    public static void init() {
        if (System.getenv("ZAIA_AUTOTEST") != null && FMLEnvironment.dist == Dist.CLIENT) MinecraftForge.EVENT_BUS.register(AutoTestClient.class);
    }

    static void say(String s) { log.add(s); System.out.println("[ZAIA-AUTOTEST] " + s); }

    static ItemStack ball(EntityType<?> type, ServerLevel l, ServerPlayer owner, boolean master) {
        Entity e = type.create(l);
        e.moveTo(origin.getX(), origin.getY(), origin.getZ());
        CompoundTag t = new CompoundTag();
        e.save(t);
        t.remove("UUID"); t.remove("Pos"); t.remove("Motion");
        Ally.tagNbt(t, owner.getUUID());
        ItemStack s = new ItemStack(master ? ZaiaPokeball.MASTER_FULL.get() : ZaiaPokeball.FULL.get());
        s.getOrCreateTag().put("Mob", t);
        s.getTag().putString("MobName", e.getName().getString());
        if (e instanceof LivingEntity le) { s.getTag().putFloat("Hp", le.getHealth()); s.getTag().putFloat("MaxHp", le.getMaxHealth()); }
        e.discard();
        return s;
    }

    static void setup(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        origin = p.blockPosition();
        say("origin " + origin.toShortString());
        l.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DOMOBSPAWNING).set(false, l.getServer());
        l.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_DAYLIGHT).set(false, l.getServer());
        l.setDayTime(6000);
        EntityType<?>[] mobs = {EntityType.ZOMBIE, EntityType.SKELETON, EntityType.HUSK, EntityType.VILLAGER};
        Kind[] ks = Kind.values();
        for (int i = 0; i < 4; i++) {
            BlockPos b = origin.offset(-9 + i * 5, 0, 4);
            StationItem it = (StationItem) ZaiaPokeball.STATION_ITEMS.get(i).get();
            boolean ok = it.place(l, b, 0, null);
            stations[i] = b;
            if (!(l.getBlockEntity(b) instanceof StationBE be)) { say("FAIL station " + ks[i] + " not placed (place=" + ok + ")"); continue; }
            var inv = be.inventory();
            inv.setItem(StationBE.BALL, ball(mobs[i], l, p, false));
            inv.setItem(StationBE.FOOD, new ItemStack(Items.BREAD, 4));
            Item[] chips = switch (i) {
                case 0 -> new Item[]{ZaiaPokeball.CHIP_SPEED.get(), ZaiaPokeball.CHIP_SPEED.get(), ZaiaPokeball.CHIP_SPEED.get()};
                case 1 -> new Item[]{ZaiaPokeball.CHIP_SPEED.get(), ZaiaPokeball.CHIP_SPEED.get(), ZaiaPokeball.CHIP_YIELD.get()};
                case 2 -> new Item[]{ZaiaPokeball.CHIP_SPEED.get(), ZaiaPokeball.CHIP_YIELD.get(), ZaiaPokeball.CHIP_LIFE.get()};
                default -> new Item[]{ZaiaPokeball.CHIP_SPEED.get(), ZaiaPokeball.CHIP_SPEED.get(), ZaiaPokeball.CHIP_SPEED.get()};
            };
            for (int c = 0; c < 3; c++) inv.setItem(StationBE.CHIP0 + c, new ItemStack(chips[c], i == 1 ? 3 : 1));
            if (i == 0) be.setChoice(2);
            if (i == 2) inv.setItem(StationBE.CFG0, new ItemStack(ZaiaPokeball.ORE_CHIPS.get(1).get()));
            if (i == 3) { inv.setItem(StationBE.CFG0, new ItemStack(Items.WHEAT_SEEDS)); inv.setItem(StationBE.CFG0 + 1, new ItemStack(Items.CARROT)); inv.setItem(StationBE.CFG0 + 2, new ItemStack(Items.POTATO)); }
            say("station " + ks[i] + " placed at " + b.toShortString());
        }
        lifeStart = Ally.START_LIFE;
        // a captured husk let out next to a spider: it should fight for us
        ItemStack hb = ball(EntityType.HUSK, l, p, false);
        CompoundTag mt = hb.getTag().getCompound("Mob").copy();
        Vec3 a = Vec3.atBottomCenterOf(origin.offset(0, 0, -8));
        ally = EntityType.loadEntityRecursive(mt, l, x -> { x.moveTo(a.x, a.y, a.z, 0, 0); return x; });
        l.addFreshEntity(ally);
        enemy = EntityType.SPIDER.create(l);
        enemy.moveTo(a.x + 3, a.y, a.z, 0, 0);
        l.addFreshEntity(enemy);
        say("ally husk is ally=" + Ally.isAlly(ally) + ", spider spawned");
    }

    static void spawnWither(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        wither = EntityType.WITHER.create(l);
        wither.moveTo(origin.getX() + 0.5, origin.getY() + 1, origin.getZ() - 30.5, 0, 0);
        l.addFreshEntity(wither);
    }

    static void throwBall(ServerPlayer p, boolean master) {
        if (wither == null || !wither.isAlive()) { say("throw " + (master ? "master" : "normal") + ": wither already gone"); return; }
        PokeballEntity e = new PokeballEntity(p.serverLevel(), p);
        e.setItem(new ItemStack(master ? ZaiaPokeball.MASTER.get() : ZaiaPokeball.BALL.get()));
        Vec3 c = wither.position().add(0, wither.getBbHeight() * 0.5, 0);
        e.setPos(c.x, c.y + 3, c.z);
        e.setDeltaMovement(0, -1.2, 0);
        p.serverLevel().addFreshEntity(e);
    }

    static void checkBoss(ServerPlayer p, String when) {
        boolean alive = wither != null && wither.isAlive() && !wither.isRemoved();
        int full = 0;
        for (ItemStack s : p.getInventory().items) if (s.is(ZaiaPokeball.MASTER_FULL.get())) full++;
        say(when + ": wither alive=" + alive + ", master balls with a mob in inventory=" + full);
    }

    static void openGui(ServerPlayer p, int i) {
        if (stations[i] != null && p.serverLevel().getBlockEntity(stations[i]) instanceof StationBE be) NetworkHooks.openScreen(p, be, b -> b.writeBlockPos(stations[i]));
    }

    static void allyResult(ServerPlayer p) {
        say((ally != null && ally.isAlive() ? "PASS" : "FAIL") + " ally husk alive=" + (ally != null && ally.isAlive()) + " pos=" + (ally == null ? "-" : ally.blockPosition().toShortString()));
        say((enemy != null && !enemy.isAlive() ? "PASS" : "FAIL") + " spider killed by ally=" + (enemy != null && !enemy.isAlive()));
    }

    static void openAlly(ServerPlayer p) { if (ally instanceof net.minecraft.world.entity.Mob m && m.isAlive()) AllyMenu.open(p, m); else say("FAIL ally panel: no ally"); }

    static void recall(ServerPlayer p) {
        if (p.containerMenu instanceof AllyMenu am) { am.clickMenuButton(p, AllyMenu.B_RECALL); }
        else say("FAIL ally panel not open on server: " + p.containerMenu.getClass().getSimpleName());
    }

    static void recallCheck(ServerPlayer p) {
        boolean back = false;
        for (ItemStack s : p.getInventory().items) if (s.is(ZaiaPokeball.FULL.get()) && s.getTag() != null && s.getTag().getString("MobName").toLowerCase().contains("husk")) back = true;
        say((back && (ally == null || ally.isRemoved()) ? "PASS" : "FAIL") + " Ball button put the husk back into a ball: " + back);
    }

    static void results(ServerPlayer p, int ticks) {
        ServerLevel l = p.serverLevel();
        say("---- results after " + ticks + " ticks ----");
        for (int i = 0; i < 4; i++) {
            if (stations[i] == null || !(l.getBlockEntity(stations[i]) instanceof StationBE be)) { say("FAIL station " + i + " missing"); continue; }
            StringBuilder sb = new StringBuilder();
            for (int s = StationBE.OUT0; s < StationBE.SIZE; s++) {
                ItemStack o = be.inventory().getItem(s);
                if (!o.isEmpty()) sb.append(o.getCount()).append("x ").append(net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(o.getItem()).getPath()).append(", ");
            }
            CompoundTag mob = StationBE.mobTag(be.inventory().getItem(StationBE.BALL));
            int life = mob == null ? -1 : Ally.life(mob);
            boolean ok = be.produced > 0 && be.status() == StationBE.ST_OK;
            say((ok ? "PASS " : "FAIL ") + be.kind() + ": status=" + be.status() + " made=" + be.produced + " life " + lifeStart + " -> " + life
                    + " food left=" + be.inventory().getItem(StationBE.FOOD).getCount() + " | " + sb);
        }
        say("owner health=" + p.getHealth());
        say("ally life left (ticks)=" + (ally == null ? -1 : ally.getPersistentData().getInt(Ally.LIFE)));
        try {
            Files.write(FMLPaths.GAMEDIR.get().resolve("zaia_autotest.txt"), log, StandardCharsets.UTF_8);
        } catch (Exception ex) { ex.printStackTrace(); }
    }

    private AutoTest() { }
}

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
        if (System.getenv("ZAIA_AUTOTEST") != null && FMLEnvironment.dist == Dist.CLIENT)
            MinecraftForge.EVENT_BUS.register(System.getenv("ZAIA_AUTOTEST_SCENE") != null ? LifeTest.class : AutoTestClient.class);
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
        ally.getPersistentData().putInt(Ally.MODE, 1);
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
        if (wither instanceof net.minecraft.world.entity.Mob wm) wm.setNoAi(true);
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
        say("threw " + (master ? "Master Ball" : "Poke Ball") + " at server tick " + p.serverLevel().getGameTime());
    }

    static void checkBoss(ServerPlayer p, String when) {
        boolean alive = wither != null && wither.isAlive() && !wither.isRemoved();
        int full = 0;
        for (ItemStack s : p.getInventory().items) if (s.is(ZaiaPokeball.MASTER_FULL.get())) full++;
        int balls = p.serverLevel().getEntitiesOfClass(PokeballEntity.class, p.getBoundingBox().inflate(200)).size();
        say(when + ": wither alive=" + alive + ", master balls with a mob in inventory=" + full + ", balls still flying=" + balls + ", server tick=" + p.serverLevel().getGameTime());
    }

    static void openGui(ServerPlayer p, int i) {
        if (stations[i] != null && p.serverLevel().getBlockEntity(stations[i]) instanceof StationBE be) NetworkHooks.openScreen(p, be, b -> b.writeBlockPos(stations[i]));
    }

    static void allyResult(ServerPlayer p) {
        say((ally != null && ally.isAlive() ? "PASS" : "FAIL") + " ally husk alive=" + (ally != null && ally.isAlive()) + " pos=" + (ally == null ? "-" : ally.blockPosition().toShortString()));
        say((enemy != null && !enemy.isAlive() ? "PASS" : "FAIL") + " spider killed by ally=" + (enemy != null && !enemy.isAlive()));
    }

    /** owner in survival next to an ally zombie that is told to attack: the owner must not lose health */
    static Entity sz; static float hp0;
    static void survivalStart(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        p.teleportTo(origin.getX() + 0.5, origin.getY(), origin.getZ() - 14.5);
        p.setGameMode(net.minecraft.world.level.GameType.SURVIVAL);
        p.fallDistance = 0; p.setHealth(20f); hp0 = p.getHealth();
        ItemStack b = ball(EntityType.ZOMBIE, l, p, false);
        CompoundTag mt = b.getTag().getCompound("Mob").copy();
        Vec3 at = p.position().add(1, 0, 0);
        sz = EntityType.loadEntityRecursive(mt, l, x -> { x.moveTo(at.x, at.y, at.z, 0, 0); return x; });
        l.addFreshEntity(sz);
        if (sz instanceof net.minecraft.world.entity.Mob m) { m.setTarget(p); m.doHurtTarget(p); }
    }
    static void survivalEnd(ServerPlayer p) {
        float hp = p.getHealth();
        boolean targeting = sz instanceof net.minecraft.world.entity.Mob m && m.getTarget() == p;
        say((hp >= hp0 && !targeting ? "PASS" : "FAIL") + " survival: ally zombie next to its owner, owner health " + hp0 + " -> " + hp + ", still targeting owner=" + targeting);
        if (sz != null) sz.discard();
        p.setGameMode(net.minecraft.world.level.GameType.CREATIVE);
        p.getAbilities().flying = true; p.onUpdateAbilities();
    }

    static void openAlly(ServerPlayer p) {
        if (ally instanceof net.minecraft.world.entity.Mob m && m.isAlive()) { p.teleportTo(m.getX() + 2, m.getY(), m.getZ() + 2); AllyMenu.open(p, m); }
        else say("FAIL ally panel: no ally");
    }

    static void openGunAlly(ServerPlayer p) {
        if (gunAlly instanceof net.minecraft.world.entity.Mob m && m.isAlive()) { p.teleportTo(m.getX() + 2, m.getY(), m.getZ() + 2); AllyMenu.open(p, m); }
    }

    static void recall(ServerPlayer p) {
        if (p.containerMenu instanceof AllyMenu am) { am.clickMenuButton(p, AllyMenu.B_RECALL); }
        else say("FAIL ally panel not open on server: " + p.containerMenu.getClass().getSimpleName());
    }

    static void recallCheck(ServerPlayer p) {
        boolean back = false;
        for (ItemStack s : p.getInventory().items) if (s.is(ZaiaPokeball.FULL.get()) && s.getTag() != null && s.getTag().getString("MobName").toLowerCase().contains("husk")) back = true;
        say((back && (ally == null || ally.isRemoved()) ? "PASS" : "FAIL") + " Ball button put the husk back into a ball: " + back);
    }

    // ---------- other ZAIA mods (found through the registry / reflection, they may be missing) ----------
    static BlockPos inf, melt, drone;

    static net.minecraft.world.item.Item item(String id) { return net.minecraftforge.registries.ForgeRegistries.ITEMS.getValue(new net.minecraft.resources.ResourceLocation(id)); }

    static boolean useOn(ServerPlayer p, String id, BlockPos target) {
        net.minecraft.world.item.Item it = item(id);
        if (it == null || it == Items.AIR) { say("FAIL item missing: " + id); return false; }
        p.setYRot(0); p.setYHeadRot(0);
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(it));
        var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(target.below()).add(0, 0.5, 0), net.minecraft.core.Direction.UP, target.below(), false);
        var r = it.useOn(new net.minecraft.world.item.context.UseOnContext(p, net.minecraft.world.InteractionHand.MAIN_HAND, hit));
        p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY);
        return r.consumesAction();
    }

    static Entity gunAlly, gunTarget;
    static ItemStack gunBox;
    /** a captured skeleton holding a real TACZ gun (empty magazine) with a matching ammo box, next to a zombie */
    static void gunSetup(ServerPlayer p, ServerLevel l) {
        boolean v = PokeballEntity.interactive(EntityType.VILLAGER.create(l)), h = PokeballEntity.interactive(EntityType.HORSE.create(l)),
                pig = PokeballEntity.interactive(EntityType.PIG.create(l)), tr = PokeballEntity.interactive(EntityType.WANDERING_TRADER.create(l)), z = PokeballEntity.interactive(EntityType.ZOMBIE.create(l));
        say((v && h && pig && tr && !z ? "PASS" : "FAIL") + " uncatchable (trade/ride): villager=" + v + " horse=" + h + " pig=" + pig + " trader=" + tr + ", zombie catchable=" + !z);
        if (!net.minecraftforge.fml.ModList.get().isLoaded("tacz")) { say("TACZ not loaded: real gun test skipped"); return; }
        try {
            ItemStack gun = new ItemStack(item("tacz:modern_kinetic_gun"));
            gun.getOrCreateTag().putString("GunId", "tacz:glock_17");
            gun.getTag().putString("GunFireMode", "SEMI");
            gun.getTag().putInt("GunCurrentAmmoCount", 0);
            Object idx = ((java.util.Optional<?>) Class.forName("com.tacz.guns.api.TimelessAPI").getMethod("getCommonGunIndex", net.minecraft.resources.ResourceLocation.class)
                    .invoke(null, new net.minecraft.resources.ResourceLocation("tacz:glock_17"))).orElse(null);
            String ammoId = idx == null ? "?" : idx.getClass().getMethod("getGunData").invoke(idx).getClass().getMethod("getAmmoId").invoke(idx.getClass().getMethod("getGunData").invoke(idx)).toString();
            say("TACZ glock_17 index found=" + (idx != null) + " ammo=" + ammoId + " isGun=" + Guns.isGun(gun) + " damage=" + Guns.damage(gun));
            gunBox = new ItemStack(item("tacz:ammo_box"));
            gunBox.getOrCreateTag().putString("AmmoId", ammoId);
            gunBox.getTag().putInt("AmmoCount", 30);
            ItemStack wrong = new ItemStack(item("tacz:ammo_box"));
            wrong.getOrCreateTag().putString("AmmoId", "tacz:none_such");
            wrong.getTag().putInt("AmmoCount", 30);
            ItemStack emptyBox = gunBox.copy(); emptyBox.getTag().putInt("AmmoCount", 0);
            say("panel status: matching box=" + Guns.status(gun, gunBox) + " (0 ready), wrong ammo=" + Guns.status(gun, wrong) + " (2), empty box=" + Guns.status(gun, emptyBox) + " (3), nothing=" + Guns.status(gun, ItemStack.EMPTY) + " (1)");
            ItemStack b = ball(EntityType.SKELETON, l, p, false);
            Vec3 a = Vec3.atBottomCenterOf(origin.offset(30, 0, 30));
            gunAlly = EntityType.loadEntityRecursive(b.getTag().getCompound("Mob").copy(), l, x -> { x.moveTo(a.x, a.y, a.z, 0, 0); return x; });
            gunAlly.getPersistentData().putInt(Ally.MODE, 1);
            l.addFreshEntity(gunAlly);
            if (gunAlly instanceof net.minecraft.world.entity.Mob m) { Guns.equip(m, gun); Guns.bag(m).setItem(0, gunBox); gunBox = Guns.bag(m).getItem(0); }
            gunTarget = EntityType.ZOMBIE.create(l);
            gunTarget.moveTo(a.x + 7, a.y, a.z, 0, 0);
            ((net.minecraft.world.entity.Mob) gunTarget).setNoAi(true);
            l.addFreshEntity(gunTarget);
        } catch (Throwable e) { say("FAIL TACZ gun setup: " + e); }
    }
    static BlockPos bomb;
    /** a thrown Fusion Core far from everything else */
    static void bombSetup(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        bomb = origin.offset(-40, 0, 40);
        try {
            var type = net.minecraftforge.registries.ForgeRegistries.ENTITY_TYPES.getValue(new net.minecraft.resources.ResourceLocation("zaiagadgets:fusion_bomb"));
            Entity b = type.create(l);
            b.moveTo(bomb.getX() + 0.5, bomb.getY() + 3, bomb.getZ() + 0.5, 0, 0);
            l.addFreshEntity(b);
            say("Fusion Core bomb thrown at " + bomb.toShortString() + " dirt below=" + l.getBlockState(bomb.below(2)).getBlock());
        } catch (Throwable e) { say("FAIL Fusion Core bomb: " + e); }
    }
    static void bombResult(ServerLevel l) {
        if (bomb == null) return;
        boolean hole = l.getBlockState(bomb.below(2)).isAir(), far = l.getBlockState(bomb.offset(6, -2, 0)).isAir();
        long left = l.getEntitiesOfClass(Entity.class, new net.minecraft.world.phys.AABB(bomb).inflate(8), e -> e.getType().toShortString().equals("fusion_bomb")).size();
        say((hole && far && left == 0 ? "PASS" : "FAIL") + " Fusion Core bomb exploded and broke blocks: crater at center=" + hole + ", 6 blocks out=" + far + ", bomb entities left=" + left);
    }

    static void gunResult() {
        if (gunAlly == null) return;
        int left = -1;
        try { left = gunBox.getTag().getInt("AmmoCount"); } catch (Throwable ignored) { }
        say(((gunTarget != null && !gunTarget.isAlive() && left >= 0 && left < 30) ? "PASS" : "FAIL") + " ally skeleton with a TACZ Glock killed the zombie: zombie alive=" + (gunTarget != null && gunTarget.isAlive())
                + ", rounds left in box " + left + "/30, ally alive=" + gunAlly.isAlive());
    }

    static void otherSetup(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        gunSetup(p, l);
        inf = origin.offset(17, 0, 0);
        say("infinity generator placed=" + useOn(p, "zaiagadgets:infinity_generator", inf) + " block=" + l.getBlockState(inf).getBlock());
        if (l.getBlockEntity(inf) instanceof net.minecraft.world.Container box) box.setItem(0, new ItemStack(item("zaiagadgets:fusion_core")));
        else say("FAIL fusion generator has no core slot");
        melt = inf.offset(2, 0, 1);
        say("cobble melter placed=" + useOn(p, "zaiacrusher:cobble_melter", melt) + " block=" + l.getBlockState(melt).getBlock());
        var top = l.getBlockEntity(melt.above(8));
        if (top != null) top.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ITEM_HANDLER, net.minecraft.core.Direction.UP).ifPresent(h -> {
            int in = 0;
            for (int i = 0; i < 4; i++) in += 64 - h.insertItem(0, new ItemStack(Items.COBBLESTONE, 64), false).getCount();
            say("cobble pushed into melter top: " + in);
        }); else say("FAIL melter top has no block entity");
        // sentry mount check: a cow and a big slime holding a crossbow (stands in for a TACZ gun)
        var cow = EntityType.COW.create(l); cow.moveTo(origin.getX() - 22.5, origin.getY(), origin.getZ() - 20.5, 0, 0);
        cow.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW)); cow.setNoAi(true); l.addFreshEntity(cow);
        var sl = EntityType.SLIME.create(l); { CompoundTag st = new CompoundTag(); sl.saveWithoutId(st); st.putInt("Size", 2); sl.load(st); } sl.moveTo(origin.getX() - 19.5, origin.getY(), origin.getZ() - 20.5, 0, 0);
        sl.setItemSlot(net.minecraft.world.entity.EquipmentSlot.MAINHAND, new ItemStack(Items.CROSSBOW)); sl.setNoAi(true); l.addFreshEntity(sl);
        drone = origin.offset(10, 0, -6);
        say("drone placed=" + useOn(p, "zaiagadgets:drone", drone) + " block=" + l.getBlockState(drone).getBlock());
        // batteries
        try {
            Class<?> ch = Class.forName("zaia.gadgets.Charge");
            var get = ch.getMethod("get", ItemStack.class); var cap = ch.getMethod("cap", ItemStack.class); var ext = ch.getMethod("extract", ItemStack.class, int.class, boolean.class);
            ItemStack b1 = new ItemStack(item("zaiagadgets:drone_battery")), b3 = new ItemStack(item("zaiagadgets:drone_battery_3")), bi = new ItemStack(item("zaiagadgets:drone_battery_infinity"));
            int c1 = (Integer) cap.invoke(null, b1), c3 = (Integer) cap.invoke(null, b3), before = (Integer) get.invoke(null, bi);
            int took = (Integer) ext.invoke(null, bi, 5000, false), after = (Integer) get.invoke(null, bi);
            say((c3 == c1 * 16 ? "PASS" : "FAIL") + " battery III holds 16x battery I (" + c1 + " -> " + c3 + ")");
            say((took == 5000 && after == before ? "PASS" : "FAIL") + " infinity battery gave " + took + " FE and still has " + after + "/" + before);
        } catch (Throwable e) { say("FAIL batteries: " + e); }
        // C key (specialvats)
        try {
            var tog = Class.forName("zaia.vats.Holster").getMethod("toggle", ServerPlayer.class);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, new ItemStack(Items.IRON_SWORD));
            p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, new ItemStack(Items.SHIELD));
            tog.invoke(null, p);
            boolean empty = p.getMainHandItem().isEmpty() && p.getOffhandItem().isEmpty();
            boolean stored = p.getInventory().contains(new ItemStack(Items.IRON_SWORD)) && p.getInventory().contains(new ItemStack(Items.SHIELD));
            tog.invoke(null, p);
            boolean back = p.getMainHandItem().is(Items.IRON_SWORD) && p.getOffhandItem().is(Items.SHIELD);
            say((empty && stored && back ? "PASS" : "FAIL") + " C key: both hands emptied=" + empty + ", items in backpack=" + stored + ", C again gave them back=" + back);
            p.setItemInHand(net.minecraft.world.InteractionHand.MAIN_HAND, ItemStack.EMPTY); p.setItemInHand(net.minecraft.world.InteractionHand.OFF_HAND, ItemStack.EMPTY);
            p.getInventory().clearOrCountMatchingItems(x -> x.is(Items.IRON_SWORD) || x.is(Items.SHIELD), -1, p.inventoryMenu.getCraftSlots());
        } catch (Throwable e) { say("FAIL C key: " + e); }
        // Workbench sees every recipe type
        try {
            var m = Class.forName("zaia.bench.Planner").getDeclaredMethod("index", ServerLevel.class, boolean.class);
            m.setAccessible(true);
            java.util.Map<?, ?> idx = (java.util.Map<?, ?>) m.invoke(null, l, false);
            boolean glass = idx.containsKey(Items.GLASS), cut = idx.containsKey(Items.STONE_BRICK_WALL), crafting = idx.containsKey(Items.CHEST);
     int guns = 0;
            try { var tg = Class.forName("zaia.bench.Planner").getDeclaredMethod("tagged", ServerLevel.class); tg.setAccessible(true); guns = ((java.util.Map<?, ?>) tg.invoke(null, l)).size(); } catch (Throwable ignored) { }
            say("Workbench recipes with NBT results (TACZ guns need TACZ, not in this test): " + guns);
            say((glass && crafting ? "PASS" : "FAIL") + " Workbench recipes: " + idx.size() + " items, furnace (glass)=" + glass + ", stonecutter (stone brick wall)=" + cut + ", crafting (chest)=" + crafting);
        } catch (Throwable e) { say("FAIL Workbench index: " + e); }
    }

    static void otherResults(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        gunResult();
        bombResult(l);
        if (melt == null) return;
        int[] fe = {-1}, lava = {-1};
        var mid = l.getBlockEntity(melt.offset(1, 2, 0));
        if (mid != null) mid.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.ENERGY, net.minecraft.core.Direction.EAST).ifPresent(e -> fe[0] = e.getEnergyStored());
        var bottom = l.getBlockEntity(melt);
        if (bottom != null) bottom.getCapability(net.minecraftforge.common.capabilities.ForgeCapabilities.FLUID_HANDLER, net.minecraft.core.Direction.DOWN).ifPresent(f -> lava[0] = f.getFluidInTank(0).getAmount());
        say((fe[0] > 0 ? "PASS" : "FAIL") + " Fusion Generator (with a Fusion Core) powered the melter: melter FE=" + fe[0]);
        say((lava[0] > 0 ? "PASS" : "FAIL") + " Cobble Melter made lava: " + lava[0] + " mB");
        say((l.getBlockState(drone).getBlock() != net.minecraft.world.level.block.Blocks.AIR ? "PASS" : "FAIL") + " drone block with the new model placed");
    }

    static void results(ServerPlayer p, int ticks) {
        otherResults(p);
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


    // ---------------- Fusion Atomic X ----------------
    static BlockPos atom, atomTop;
    static int atomGround;
    static final java.util.List<BlockPos> atomLeaves = new ArrayList<>();
    static final java.util.List<BlockPos> atomGrass = new ArrayList<>();

    /** a 24 high stone hill around the bomb site (the flat world is too thin for a crater) */
    static void atomicTerrain(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        atom = origin.offset(0, 0, 90);
        int g = atom.getY() - 1;
        atomGround = g + 24;
        var stone = net.minecraft.world.level.block.Blocks.STONE.defaultBlockState();
        var grass = net.minecraft.world.level.block.Blocks.GRASS_BLOCK.defaultBlockState();
        var m = new BlockPos.MutableBlockPos();
        for (int dx = -56; dx <= 56; dx++) for (int dz = -56; dz <= 56; dz++) {
            for (int y = g + 1; y <= atomGround; y++) l.setBlock(m.set(atom.getX() + dx, y, atom.getZ() + dz), y == atomGround ? grass : stone, 2 | 16);
        }
        // trees at 20 / 28 / 40 blocks from ground zero
        for (int r : new int[]{20, 28, 40}) {
            BlockPos b = new BlockPos(atom.getX() + r, atomGround + 1, atom.getZ());
            for (int y = 0; y < 4; y++) l.setBlock(b.above(y), net.minecraft.world.level.block.Blocks.OAK_LOG.defaultBlockState(), 2 | 16);
            for (int dx = -2; dx <= 2; dx++) for (int dz = -2; dz <= 2; dz++) for (int y = 3; y <= 5; y++) {
                BlockPos q = b.offset(dx, y, dz);
                if (l.getBlockState(q).isAir()) { l.setBlock(q, net.minecraft.world.level.block.Blocks.OAK_LEAVES.defaultBlockState(), 2 | 16); atomLeaves.add(q.immutable()); }
            }
        }
        for (int r : new int[]{25, 31, 40}) atomGrass.add(new BlockPos(atom.getX(), atomGround, atom.getZ() + r));
        atomTop = new BlockPos(atom.getX(), atomGround + 1, atom.getZ());
        say("atomic hill built, ground y=" + atomGround + ", leaves=" + atomLeaves.size());
    }

    static net.minecraft.world.level.block.Block atomBlock() { return net.minecraftforge.registries.ForgeRegistries.BLOCKS.getValue(new net.minecraft.resources.ResourceLocation("zaiagadgets:fusion_atomic_x")); }
    static boolean atomPlaced;
    static void atomicPlace(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        atomPlaced = useOn(p, "zaiagadgets:fusion_atomic_x", atomTop);
        int parts = 0;
        for (int x = 0; x < 2; x++) for (int y = 0; y < 4; y++) for (int z = 0; z < 2; z++) if (l.getBlockState(atomTop.offset(x, y, z)).is(atomBlock())) parts++;
        say((atomPlaced && parts == 16 ? "PASS" : "FAIL") + " Fusion Atomic X placed as 2x4x2: parts=" + parts + "/16");
    }

    /** right click the bomb like a player: opens the screen */
    static void atomicOpen(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        var st = l.getBlockState(atomTop);
        var hit = new net.minecraft.world.phys.BlockHitResult(Vec3.atCenterOf(atomTop), net.minecraft.core.Direction.UP, atomTop, false);
        var r = st.use(l, p, net.minecraft.world.InteractionHand.MAIN_HAND, hit);
        say((p.containerMenu.getClass().getSimpleName().equals("AtomicMenu") ? "PASS" : "FAIL") + " right click opened the Fusion Atomic X screen (result " + r + ")");
    }

    static void atomicButton(ServerPlayer p, int id) {
        boolean ok = p.containerMenu.getClass().getSimpleName().equals("AtomicMenu") && p.containerMenu.clickMenuButton(p, id);
        var be = p.serverLevel().getBlockEntity(atomTop);
        say((ok ? "PASS" : "FAIL") + " screen button " + id + " accepted; delay index/left ticks = " + (be == null ? "no block entity" : "ok (" + p.containerMenu.getClass().getSimpleName() + ")"));
    }

    static void atomicResults(ServerPlayer p) {
        ServerLevel l = p.serverLevel();
        int minY = l.getMinBuildHeight();
        var c = atomTop;
        boolean gone = l.getBlockState(c).isAir() || !l.getBlockState(c).is(atomBlock());
        say((gone ? "PASS" : "FAIL") + " bomb blocks removed after the countdown");
        int deep = -1;
        for (int y = atomGround; y > minY; y--) { if (!l.getBlockState(new BlockPos(c.getX(), y, c.getZ())).isAir()) { deep = y; break; } }
        say((deep <= atomGround - 8 && deep > minY + 8 ? "PASS" : "FAIL") + " crater is deep but does not reach bedrock: first solid block going down is y=" + deep + " (bedrock top " + (minY + 4) + ", ground was " + atomGround + ")");
        say((l.getBlockState(new BlockPos(c.getX(), minY, c.getZ())).is(net.minecraft.world.level.block.Blocks.BEDROCK) ? "PASS" : "FAIL") + " bedrock layer untouched");
        int leaves = 0;
        for (BlockPos q : atomLeaves) if (l.getBlockState(q).is(net.minecraft.world.level.block.Blocks.OAK_LEAVES)) leaves++;
        say("leaves left " + leaves + "/" + atomLeaves.size() + " (trees at 20/28/40 blocks; map is 4x smaller in the test: crater 20, flatten 31, leaves 32, edge 48)");
        int far = 0;
        for (int dx = 33; dx <= 47; dx++) for (int dz = -3; dz <= 3; dz++) if (!l.getBlockState(new BlockPos(c.getX() - dx, atomGround, c.getZ() + dz)).isAir()) far++;
        say((far > 0 ? "PASS" : "FAIL") + " far edge (33..47 blocks) is not flattened: " + far + " ground blocks standing");
        int coarse = 0;
        for (int dx = 33; dx <= 47; dx++) for (int dz = -20; dz <= 20; dz++) if (l.getBlockState(new BlockPos(c.getX() - dx, atomGround, c.getZ() + dz)).is(net.minecraft.world.level.block.Blocks.COARSE_DIRT)) coarse++;
        say((coarse > 0 ? "PASS" : "FAIL") + " grass turned to coarse dirt near the edge: " + coarse + " blocks");
        try { Files.write(FMLPaths.GAMEDIR.get().resolve("zaia_autotest.txt"), log, StandardCharsets.UTF_8); } catch (Exception ex) { ex.printStackTrace(); }
    }

    private AutoTest() { }
}

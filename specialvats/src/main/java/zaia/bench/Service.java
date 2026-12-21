package zaia.bench;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.items.ItemHandlerHelper;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

/** Server side of the workbench: list, plan, craft. */
final class Service {
    /** no bench block at the origin = the Pip-Boy CRAFT page: 2x2 recipes only, materials around the player */
    static boolean pip(ServerPlayer p, BlockPos o) { return !(p.serverLevel().getBlockState(o).getBlock() instanceof BenchBlock); }

    static boolean cook(ServerPlayer p, BlockPos o) { return p.serverLevel().getBlockState(o).getBlock() instanceof CookBlock; }
    static boolean food(Item it) { return it.isEdible(); }
    static int benchKind(ServerPlayer p, BlockPos o) { return p.serverLevel().getBlockState(o).getBlock() instanceof BenchBlock b ? b.kind : 0; }

    /** 0 weapons, 1 armor, 2 tools, 3 everything else (blocks, materials) */
    static int kindOf(Item it) {
        var k = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(it);
        java.util.Set<String> t = new java.util.HashSet<>();
        if (k != null) java.util.Collections.addAll(t, k.getPath().split("_"));
        if (it instanceof net.minecraft.world.item.ArmorItem || it instanceof net.minecraft.world.item.ShieldItem || it instanceof net.minecraft.world.item.ElytraItem || it instanceof net.minecraft.world.item.HorseArmorItem
            || t.contains("helmet") || t.contains("chestplate") || t.contains("leggings") || t.contains("boots") || t.contains("armor")) return 1;
        if (it instanceof net.minecraft.world.item.SwordItem || it instanceof net.minecraft.world.item.BowItem || it instanceof net.minecraft.world.item.CrossbowItem || it instanceof net.minecraft.world.item.TridentItem || it instanceof net.minecraft.world.item.ArrowItem
            || t.contains("sword") || t.contains("dagger") || t.contains("spear") || t.contains("knife") || t.contains("bow") || t.contains("crossbow") || t.contains("arrow") || t.contains("bolt") || t.contains("ammo") || t.contains("katana") || t.contains("halberd")) return 0;
        if (it instanceof net.minecraft.world.item.DiggerItem || it instanceof net.minecraft.world.item.ShearsItem || it instanceof net.minecraft.world.item.FlintAndSteelItem || it instanceof net.minecraft.world.item.FishingRodItem
            || it instanceof net.minecraft.world.item.SpyglassItem || it instanceof net.minecraft.world.item.BucketItem || new net.minecraft.world.item.ItemStack(it).is(net.minecraft.tags.ItemTags.TOOLS)
            || t.contains("pickaxe") || t.contains("axe") || t.contains("shovel") || t.contains("hoe") || t.contains("hammer") || t.contains("wrench") || t.contains("saw") || t.contains("sickle") || t.contains("paxel") || t.contains("compass") || t.contains("clock") || t.contains("brush")) return 2;
        return 3;
    }

    /** cooking station shows only food; each bench shows its own kind (never food); Pip-Boy shows all */
    static boolean allowed(ServerPlayer p, BlockPos o, Item it) {
        if (pip(p, o)) return true;
        if (cook(p, o)) return food(it);
        return !food(it) && kindOf(it) == benchKind(p, o);
    }

    static boolean valid(ServerPlayer p, BlockPos o) {
        if (pip(p, o)) return p.blockPosition().distManhattan(o) <= 4;
        if (p.distanceToSqr(Vec3.atCenterOf(o)) > 100) return false;
        BlockState s = p.serverLevel().getBlockState(o);
        return s.getValue(BenchBlock.PART) == 0;
    }

    private static Storage storage(ServerPlayer p, BlockPos o) {
        if (pip(p, o)) return Storage.scan(p.serverLevel(), o, null);
        return Storage.scan(p.serverLevel(), o, p.serverLevel().getBlockState(o).getValue(BenchBlock.FACING));
    }

    static void open(ServerPlayer p, BlockPos o) {
        List<ResourceLocation> others = new ArrayList<>();
        List<ResourceLocation> can = list(p, o, others);
        Net.toClient(p, new Net.Open(o, BenchConfig.RADIUS.get(), can, others));
    }

    /** last list per player + bench: the same stock opens instantly (the list is the expensive part of opening the bench) */
    private record Cached(Object rm, Map<Item, Integer> base, boolean pip, List<ResourceLocation> can, List<ResourceLocation> others) { }
    private static final Map<String, Cached> LAST = new java.util.HashMap<>();
    private static final Map<String, Integer> ROT = new java.util.HashMap<>();
    /** the highlight pass is a quick check, not the exact plan: smaller search per item, and a time limit for the whole pass; the detail view still plans with the full budget */
    private static final int LIST_BUDGET = 3000;
    private static final long LIST_NANOS = 250_000_000L;

    static List<ResourceLocation> list(ServerPlayer p, BlockPos o, List<ResourceLocation> others) {
        Storage stg = storage(p, o);
        Map<Item, Integer> base = stg.count(p);
        boolean pipMode = pip(p, o);
        String ck = p.getUUID() + ":" + o.asLong() + ":" + (cook(p, o) ? "c" : "w" + benchKind(p, o));
        Object rm = p.serverLevel().getRecipeManager();
        Cached hit = LAST.get(ck);
        if (hit != null && hit.rm() != rm) { LAST.clear(); hit = null; }
        if (hit != null && hit.rm() == rm && hit.pip() == pipMode && hit.base().equals(base)) { others.addAll(hit.others()); return new ArrayList<>(hit.can()); }
        Planner.Ctx c = Planner.ctx(p.serverLevel(), base, pipMode);
        c.limit = LIST_BUDGET;
        List<ResourceLocation> out = new ArrayList<>();
        long t0 = System.nanoTime();
        boolean capped = false;
        List<Item> keys = new ArrayList<>(c.idx.keySet());
        int n = keys.size(), start = n == 0 ? 0 : ROT.getOrDefault(ck, 0) % n, stop = -1;
        for (int k = 0; k < n; k++) {
            Item it = keys.get((start + k) % n);
            if (!allowed(p, o, it)) continue;
            if (!c.reach.contains(it)) { others.add(ForgeRegistries.ITEMS.getKey(it)); continue; }
            if (!capped && System.nanoTime() - t0 > LIST_NANOS) { capped = true; stop = (start + k) % n; }
            if (!capped && Planner.test(c, it, 1)) out.add(ForgeRegistries.ITEMS.getKey(it)); else others.add(ForgeRegistries.ITEMS.getKey(it));
        }
        if (capped) ROT.put(ck, stop);      // the next pass starts where this one ran out of time, so the same items are not always the ones left out
        for (var e : Planner.tagged(p.serverLevel()).entrySet()) {
            if (!allowed(p, o, e.getValue().result())) continue;
            ResourceLocation key = tagId(e.getKey());
            if (!capped && System.nanoTime() - t0 > LIST_NANOS) capped = true;
            if (!capped && Planner.testRec(c, e.getValue(), 1)) out.add(key); else others.add(key);
        }
        com.mojang.logging.LogUtils.getLogger().info("[zaiabench] sources={} stock={} reachable={} craftable={} took {} ms{}", stg.sourceCount(), base.size(), c.reach.size(), out.size(), (System.nanoTime() - t0) / 1000000, capped ? " (time limit hit: some items are shown as not craftable; the next open continues from there)" : "");
        if (!capped) {
            if (LAST.size() > 16) LAST.clear();
            LAST.put(ck, new Cached(rm, new java.util.HashMap<>(base), pipMode, new ArrayList<>(out), new ArrayList<>(others)));
        }
        return out;
    }

    /** recipes with an NBT result travel as zaiarecipe:<namespace>/<path> */
    static ResourceLocation tagId(ResourceLocation recipe) { return new ResourceLocation("zaiarecipe", recipe.getNamespace() + "/" + recipe.getPath()); }
    public static ResourceLocation recipeOf(ResourceLocation id) {
        if (!id.getNamespace().equals("zaiarecipe")) return null;
        String s = id.getPath(); int i = s.indexOf('/');
        return i < 0 ? null : new ResourceLocation(s.substring(0, i), s.substring(i + 1));
    }

    private static Net.Detail detailTagged(ServerPlayer p, BlockPos o, ResourceLocation id, Planner.Rec r, int units) {
        List<Net.Cnt> none = List.of();
        Map<Item, Integer> base = storage(p, o).count(p);
        int max = Planner.maxRec(Planner.ctx(p.serverLevel(), base, false), r, BenchConfig.MAX_UNITS.get());
        if (max <= 0) return new Net.Detail(id, 0, 0, none, none, none);
        int u = units < 0 ? max : Math.max(1, Math.min(units, max));
        Planner.Ctx c = Planner.ctx(p.serverLevel(), base, false);
        if (!Planner.freshRec(c, r, u)) return new Net.Detail(id, 0, max, none, none, none);
        List<Net.Cnt> steps = new ArrayList<>(), uses = new ArrayList<>(), extra = new ArrayList<>();
        for (Planner.Step s : c.steps) if (s.rec() != r) steps.add(new Net.Cnt(ForgeRegistries.ITEMS.getKey(s.rec().result()), s.crafts() * s.rec().out()));
        for (var e : Planner.delta(base, c.st).entrySet()) {
            ResourceLocation k = ForgeRegistries.ITEMS.getKey(e.getKey());
            if (e.getValue() < 0) uses.add(new Net.Cnt(k, -e.getValue())); else extra.add(new Net.Cnt(k, e.getValue()));
        }
        return new Net.Detail(id, u, max, steps, uses, extra);
    }

    private static void craftTagged(ServerPlayer p, BlockPos o, Planner.Rec r, int units) {
        Storage st = storage(p, o);
        Map<Item, Integer> base = st.count(p);
        int max = Planner.maxRec(Planner.ctx(p.serverLevel(), base, false), r, BenchConfig.MAX_UNITS.get());
        int u = units < 0 ? max : Math.min(units, max);
        Planner.Ctx c = Planner.ctx(p.serverLevel(), base, false);
        if (u <= 0 || !Planner.freshRec(c, r, u)) { p.displayClientMessage(Component.translatable("msg.zaiabench.fail"), true); return; }
        Map<Item, Integer> d = Planner.delta(base, c.st);
        for (var e : d.entrySet()) if (e.getValue() < 0 && st.extract(p, e.getKey(), -e.getValue(), true) < -e.getValue()) { p.displayClientMessage(Component.translatable("msg.zaiabench.fail"), true); return; }
        for (var e : d.entrySet()) if (e.getValue() < 0) st.extract(p, e.getKey(), -e.getValue(), false);
        for (var e : d.entrySet()) { int n = e.getValue(); while (n > 0) { int k = Math.min(n, e.getKey().getMaxStackSize()); ItemHandlerHelper.giveItemToPlayer(p, new ItemStack(e.getKey(), k)); n -= k; } }
        for (int i = 0; i < u; i++) ItemHandlerHelper.giveItemToPlayer(p, r.stack().copy());
        p.displayClientMessage(Component.translatable("msg.zaiabench.done", r.stack().getHoverName(), u * r.stack().getCount()), true);
        open(p, o);
    }

    static Net.Detail detail(ServerPlayer p, BlockPos o, ResourceLocation id, int units) {
        ResourceLocation rid = recipeOf(id);
        if (rid != null) {
            Planner.Rec r = Planner.tagged(p.serverLevel()).get(rid);
            if (r != null && allowed(p, o, r.result())) return detailTagged(p, o, id, r, units);
            return new Net.Detail(id, 0, 0, List.of(), List.of(), List.of());
        }
        Item it = ForgeRegistries.ITEMS.getValue(id);
        List<Net.Cnt> none = List.of();
        if (it == null || it == Items.AIR || !allowed(p, o, it)) return new Net.Detail(id, 0, 0, none, none, none);
        Map<Item, Integer> base = storage(p, o).count(p);
        int cap = BenchConfig.MAX_UNITS.get();
        int max = Planner.max(Planner.ctx(p.serverLevel(), base, pip(p, o)), it, cap);
        if (max <= 0) return new Net.Detail(id, 0, 0, none, none, none);
        int u = units < 0 ? max : Math.max(1, Math.min(units, max));
        Planner.Ctx c = Planner.ctx(p.serverLevel(), base, pip(p, o));
        if (!Planner.fresh(c, it, u)) return new Net.Detail(id, 0, max, none, none, none);
        List<Net.Cnt> steps = new ArrayList<>(), uses = new ArrayList<>(), extra = new ArrayList<>();
        for (Planner.Step s : c.steps) steps.add(new Net.Cnt(ForgeRegistries.ITEMS.getKey(s.rec().result()), s.crafts() * s.rec().out()));
        for (var e : Planner.delta(base, c.st).entrySet()) {
            ResourceLocation k = ForgeRegistries.ITEMS.getKey(e.getKey());
            if (e.getValue() < 0) uses.add(new Net.Cnt(k, -e.getValue()));
            else if (e.getKey() != it) extra.add(new Net.Cnt(k, e.getValue()));
        }
        return new Net.Detail(id, u, max, steps, uses, extra);
    }

    static void craft(ServerPlayer p, BlockPos o, ResourceLocation id, int units) {
        ResourceLocation rid = recipeOf(id);
        if (rid != null) {
            Planner.Rec r = Planner.tagged(p.serverLevel()).get(rid);
            if (r != null && allowed(p, o, r.result())) craftTagged(p, o, r, units);
            return;
        }
        Item it = ForgeRegistries.ITEMS.getValue(id);
        if (it == null || it == Items.AIR || !allowed(p, o, it)) return;
        Storage st = storage(p, o);
        Map<Item, Integer> base = st.count(p);
        int max = Planner.max(Planner.ctx(p.serverLevel(), base, pip(p, o)), it, BenchConfig.MAX_UNITS.get());
        int u = units < 0 ? max : Math.min(units, max);
        Planner.Ctx c = Planner.ctx(p.serverLevel(), base, pip(p, o));
        if (u <= 0 || !Planner.fresh(c, it, u)) { p.displayClientMessage(Component.translatable("msg.zaiabench.fail"), true); return; }
        Map<Item, Integer> d = Planner.delta(base, c.st);
        for (var e : d.entrySet()) {
            if (e.getValue() < 0 && st.extract(p, e.getKey(), -e.getValue(), true) < -e.getValue()) {
                p.displayClientMessage(Component.translatable("msg.zaiabench.fail"), true);
                return;
            }
        }
        for (var e : d.entrySet()) if (e.getValue() < 0) st.extract(p, e.getKey(), -e.getValue(), false);
        for (var e : d.entrySet()) {
            int n = e.getValue();
            while (n > 0) {
                int k = Math.min(n, e.getKey().getMaxStackSize());
                ItemHandlerHelper.giveItemToPlayer(p, new ItemStack(e.getKey(), k));
                n -= k;
            }
        }
        p.displayClientMessage(Component.translatable("msg.zaiabench.done", new ItemStack(it).getHoverName(), d.getOrDefault(it, u)), true);
        open(p, o);
    }

    private Service() { }
}

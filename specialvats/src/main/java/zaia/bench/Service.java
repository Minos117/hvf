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
    /** workbench hides food, cooking station shows only food, Pip-Boy shows all */
    static boolean allowed(ServerPlayer p, BlockPos o, Item it) { return pip(p, o) || cook(p, o) == food(it); }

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

    static List<ResourceLocation> list(ServerPlayer p, BlockPos o, List<ResourceLocation> others) {
        Storage stg = storage(p, o);
        Map<Item, Integer> base = stg.count(p);
        Planner.Ctx c = Planner.ctx(p.serverLevel(), base, pip(p, o));
        List<ResourceLocation> out = new ArrayList<>();
        long t0 = System.nanoTime();
        for (Item it : c.idx.keySet()) {
            if (!allowed(p, o, it)) continue;
            if (!c.reach.contains(it)) { others.add(ForgeRegistries.ITEMS.getKey(it)); continue; }
            if (Planner.test(c, it, 1)) out.add(ForgeRegistries.ITEMS.getKey(it)); else others.add(ForgeRegistries.ITEMS.getKey(it));
        }
        for (var e : Planner.tagged(p.serverLevel()).entrySet()) {
            if (!allowed(p, o, e.getValue().result())) continue;
            ResourceLocation key = tagId(e.getKey());
            if (Planner.testRec(c, e.getValue(), 1)) out.add(key); else others.add(key);
        }
        var log = com.mojang.logging.LogUtils.getLogger();
        log.info("[zaiabench] sources={} stock={} reachable={} craftable={} took {} ms", stg.sourceCount(), base.size(), c.reach.size(), out.size(), (System.nanoTime() - t0) / 1000000);
        int armorIdx = 0, armorOk = 0;
        for (Item it : c.idx.keySet()) if (it instanceof net.minecraft.world.item.ArmorItem) { armorIdx++; if (out.contains(ForgeRegistries.ITEMS.getKey(it))) armorOk++; }
        log.info("[zaiabench] armor in index={} craftable={}; iron_chestplate indexed={} ; iron_ingot stock={}", armorIdx, armorOk, c.idx.containsKey(Items.IRON_CHESTPLATE), base.getOrDefault(Items.IRON_INGOT, 0));
        int shown = 0;
        for (Item it : c.idx.keySet()) {
            var k = ForgeRegistries.ITEMS.getKey(it);
            if (k == null || !(k.getPath().contains("hammer") || k.getPath().endsWith("iron_chestplate") || k.getPath().endsWith("iron_helmet") || k.getPath().endsWith("diamond_sword")) || shown++ >= 14) continue;
            StringBuilder sb = new StringBuilder();
            for (Planner.Rec r : c.idx.get(it)) {
                sb.append(" [");
                for (Planner.Req q : r.reqs()) {
                    boolean any = false;
                    for (Item x : q.opts()) if (c.reach.contains(x)) { any = true; break; }
                    sb.append(q.n()).append("x").append(q.opts().length).append("opts").append(any ? "+" : "-").append(" ");
                }
                sb.append("]");
            }
            log.info("[zaiabench] {} reach={} craftable={} recipes:{}", k, c.reach.contains(it), out.contains(k), sb);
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

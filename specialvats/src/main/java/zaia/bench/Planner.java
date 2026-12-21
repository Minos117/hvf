package zaia.bench;

import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.CraftingRecipe;
import net.minecraft.world.item.crafting.CustomRecipe;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.RecipeType;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Works out how to make an item from the stock, crafting every missing intermediate on the way (log -> planks -> sticks -> tool). */
public final class Planner {
    static final int MAXD = 8, BUDGET = 30000;

    record Req(Item[] opts, int n) { }
    record Rec(Item result, int out, List<Req> reqs, ItemStack stack) {
        Rec(Item result, int out, List<Req> reqs) { this(result, out, reqs, null); }
    }
    record Step(Rec rec, int crafts) { }

    private static RecipeManager cacheKey;
    private static Map<Item, List<Rec>> cache, cacheSmall;
    /** recipes whose result carries NBT (TACZ guns, attachments, ...), keyed by recipe id; Workbench only */
    private static Map<net.minecraft.resources.ResourceLocation, Rec> tagged = new LinkedHashMap<>();
    static synchronized Map<net.minecraft.resources.ResourceLocation, Rec> tagged(ServerLevel l) { index(l, false); return tagged; }

    /** ingredients with amounts; TACZ gun smith recipes keep them in getInputs() (ingredient + count) */
    public static List<Ingredient> ings(net.minecraft.world.item.crafting.Recipe<?> r, List<Integer> counts) {
        List<Ingredient> out = new ArrayList<>();
        try {
            var m = r.getClass().getMethod("getInputs");
            Object list = m.invoke(r);
            if (list instanceof List<?> li && !li.isEmpty()) {
                for (Object gi : li) {
                    Ingredient ing = (Ingredient) gi.getClass().getMethod("getIngredient").invoke(gi);
                    int n = ((Number) gi.getClass().getMethod("getCount").invoke(gi)).intValue();
                    out.add(ing); counts.add(Math.max(1, n));
                }
                return out;
            }
        } catch (Throwable ignored) { }
        for (Ingredient ing : r.getIngredients()) { out.add(ing); counts.add(1); }
        return out;
    }

    private static boolean taczType(net.minecraft.world.item.crafting.Recipe<?> r) {
        var t = net.minecraftforge.registries.ForgeRegistries.RECIPE_TYPES.getKey(r.getType());
        return t != null && t.getNamespace().equals("tacz");
    }

    static synchronized Map<Item, List<Rec>> index(ServerLevel l, boolean small) {
        RecipeManager rm = l.getRecipeManager();
        if (rm != cacheKey) { cache = null; cacheSmall = null; }
        if (rm == cacheKey && (small ? cacheSmall : cache) != null) return small ? cacheSmall : cache;
        Map<Item, List<Rec>> m = new HashMap<>();
        Map<net.minecraft.resources.ResourceLocation, Rec> tg = new LinkedHashMap<>();
        int skipped = 0, total = 0;
        Map<String, List<String>> why = new LinkedHashMap<>();
        for (net.minecraft.world.item.crafting.Recipe<?> r : rm.getRecipes()) {
            total++;
            // the 2x2 pocket grid only knows crafting-table recipes; the Workbench takes every recipe type of every mod (furnace, stonecutter, Create, ...)
            if (small && !(r instanceof CraftingRecipe cr && cr.canCraftInDimensions(2, 2))) continue;
            if (r.getType() == RecipeType.SMITHING) continue;
            if (taczType(r)) continue;       // TACZ guns, attachments and ammo are crafted at TACZ's own Gun Smith tables, not here
            try {
                if (r instanceof CustomRecipe) { why.computeIfAbsent("custom", k -> new ArrayList<>()).add(r.getId().toString()); continue; }
                ItemStack res = r.getResultItem(l.registryAccess());
                if (res.isEmpty()) { why.computeIfAbsent("emptyResult", k -> new ArrayList<>()).add(r.getId().toString()); continue; }
                var rk = net.minecraftforge.registries.ForgeRegistries.ITEMS.getKey(res.getItem());
                boolean withTag = !Storage.plainTag(res);
                if (withTag && rk != null && rk.getNamespace().equals("tacz") && !rk.getPath().equals("ammo_box")) continue;     // (the ammo box is a container, keep it) guns, ammo, attachments; plain TACZ items (the Gun Smith Table itself) stay craftable
                if (withTag && small) continue;
                LinkedHashMap<List<Item>, Integer> g = new LinkedHashMap<>();
                boolean bad = false;
                List<Integer> counts = new ArrayList<>();
                List<Ingredient> ingList = ings(r, counts);
                for (int ii = 0; ii < ingList.size(); ii++) {
                    Ingredient ing = ingList.get(ii);
                    int cnt = counts.get(ii);
                    if (ing.isEmpty()) continue;
                    if (ing.getClass() != Ingredient.class && ing.getClass().getSimpleName().contains("NBT")) { bad = true; break; }
                    List<Item> opts = new ArrayList<>();
                    for (ItemStack s : ing.getItems()) if (!s.isEmpty() && !opts.contains(s.getItem())) opts.add(s.getItem());
                    if (opts.isEmpty() || opts.size() > 4096) { bad = true; break; }
                    g.merge(opts, cnt, Integer::sum);
                }
                if (bad || g.isEmpty()) { why.computeIfAbsent(bad ? "badIngredient" : "noIngredients", k -> new ArrayList<>()).add(r.getId().toString()); continue; }
                List<Req> reqs = new ArrayList<>();
                for (var e : g.entrySet()) reqs.add(new Req(e.getKey().toArray(new Item[0]), e.getValue()));
                if (withTag) tg.put(r.getId(), new Rec(res.getItem(), res.getCount(), reqs, res.copy()));
                else m.computeIfAbsent(res.getItem(), k -> new ArrayList<>()).add(new Rec(res.getItem(), res.getCount(), reqs));
            } catch (Exception ex) { skipped++; }
        }
        for (var e : why.entrySet()) {
            List<String> pri = new ArrayList<>();
            for (String x : e.getValue()) if (x.contains("sword") || x.contains("chestplate") || x.contains("helmet") || x.contains("pickaxe")) pri.add(x);
            com.mojang.logging.LogUtils.getLogger().info("[zaiabench] skipped {}: {} total; gear examples: {}", e.getKey(), e.getValue().size(), pri.size() > 8 ? pri.subList(0, 8) : pri);
        }
        for (List<Rec> v : m.values()) v.sort(Comparator.comparingInt(x -> x.reqs().stream().mapToInt(Req::n).sum()));
        com.mojang.logging.LogUtils.getLogger().info("[zaiabench] recipes indexed: {} of {} crafting recipes ({} errors), {} result items", m.values().stream().mapToInt(List::size).sum(), total, skipped, m.size());
        cacheKey = rm;
        if (small) cacheSmall = m; else { cache = m; tagged = tg; }
        com.mojang.logging.LogUtils.getLogger().info("[zaiabench] recipes with NBT results (guns etc.): {}", tg.size());
        return m;
    }

    private record Ch(Item item, int d) { }

    static final class Stock {
        final HashMap<Item, Integer> m;
        private final ArrayList<Ch> log = new ArrayList<>();
        Stock(Map<Item, Integer> base) { m = new HashMap<>(base); }
        int get(Item i) { return m.getOrDefault(i, 0); }
        void add(Item i, int d) { if (d == 0) return; m.merge(i, d, Integer::sum); log.add(new Ch(i, d)); }
        int mark() { return log.size(); }
        void rollback(int mk) { while (log.size() > mk) { Ch c = log.remove(log.size() - 1); m.merge(c.item(), -c.d(), Integer::sum); } }
    }

    static final class Ctx {
        final Map<Item, List<Rec>> idx;
        final Stock st;
        final Set<Item> reach;
        final List<Step> steps = new ArrayList<>();
        final Set<Item> path = new HashSet<>();
        /** search budget per test(); the big craftable-list pass uses a smaller one */
        int limit = BUDGET;
        int budget = BUDGET;
        Ctx(Map<Item, List<Rec>> idx, Map<Item, Integer> base) { this.idx = idx; this.st = new Stock(base); this.reach = reach(idx, base); }
        void reset() { steps.clear(); path.clear(); budget = limit; }
    }

    static Ctx ctx(ServerLevel l, Map<Item, Integer> base, boolean small) { return new Ctx(index(l, small), base); }

    /** every item that could be made at all from the stock (ignores amounts): forward chaining over all recipes. Used to skip hopeless branches. */
    static Set<Item> reach(Map<Item, List<Rec>> idx, Map<Item, Integer> base) {
        Set<Item> r = new HashSet<>();
        for (var e : base.entrySet()) if (e.getValue() > 0) r.add(e.getKey());
        boolean ch = true;
        while (ch) {
            ch = false;
            for (var e : idx.entrySet()) {
                if (r.contains(e.getKey())) continue;
                for (Rec rec : e.getValue()) {
                    boolean all = true;
                    for (Req q : rec.reqs()) {
                        boolean any = false;
                        for (Item x : q.opts()) if (r.contains(x)) { any = true; break; }
                        if (!any) { all = false; break; }
                    }
                    if (all) { r.add(e.getKey()); ch = true; break; }
                }
            }
        }
        return r;
    }

    private static void remainder(Ctx c, Item item, int n) {
        if (n > 0 && item.hasCraftingRemainingItem()) {
            Item r = item.getCraftingRemainingItem();
            if (r != null) c.st.add(r, n);
        }
    }

    /** consume ingredients of r for `crafts` crafts and record the step; the caller books the products */
    private static boolean craft(Ctx c, Rec r, int crafts, int depth) {
        for (Req q : r.reqs()) if (!satisfy(c, q.opts(), q.n() * crafts, depth + 1)) return false;
        c.steps.add(new Step(r, crafts));
        return true;
    }

    private static boolean satisfy(Ctx c, Item[] opts, int n, int depth) {
        int rem = n;
        for (Item o : opts) {
            int t = Math.min(c.st.get(o), rem);
            if (t > 0) { c.st.add(o, -t); remainder(c, o, t); rem -= t; if (rem == 0) return true; }
        }
        List<Item> order = new ArrayList<>(opts.length);
        for (Item o : opts) if (c.reach.contains(o) && ready(c, o)) order.add(o);
        for (Item o : opts) if (c.reach.contains(o) && !order.contains(o)) order.add(o);
        for (Item o : order) {
            int mk = c.st.mark(), sm = c.steps.size();
            if (make(c, o, rem, depth)) return true;
            c.st.rollback(mk);
            while (c.steps.size() > sm) c.steps.remove(c.steps.size() - 1);
            if (c.budget < 0) return false;
        }
        return false;
    }

    /** true when some recipe of o can be made straight from what is in stock (used to try the likely options first) */
    private static boolean ready(Ctx c, Item o) {
        List<Rec> rs = c.idx.get(o);
        if (rs == null) return false;
        for (Rec r : rs) {
            boolean all = true;
            for (Req q : r.reqs()) {
                boolean any = false;
                for (Item x : q.opts()) if (c.st.get(x) > 0) { any = true; break; }
                if (!any) { all = false; break; }
            }
            if (all) return true;
        }
        return false;
    }

    /** get `need` of item: from stock first, then by crafting */
    private static boolean make(Ctx c, Item item, int need, int depth) {
        int t = Math.min(c.st.get(item), need);
        if (t > 0) { c.st.add(item, -t); remainder(c, item, t); need -= t; }
        if (need <= 0) return true;
        List<Rec> rs = c.idx.get(item);
        if (rs == null || !c.reach.contains(item) || depth >= MAXD || c.path.contains(item) || --c.budget < 0) return false;
        c.path.add(item);
        try {
            for (Rec r : rs) {
                int mk = c.st.mark(), sm = c.steps.size();
                int crafts = (need + r.out() - 1) / r.out();
                if (craft(c, r, crafts, depth)) {
                    c.st.add(item, crafts * r.out() - need);
                    remainder(c, item, need);
                    return true;
                }
                c.st.rollback(mk);
                while (c.steps.size() > sm) c.steps.remove(c.steps.size() - 1);
                if (c.budget < 0) return false;
            }
            return false;
        } finally { c.path.remove(item); }
    }

    /** craft at least `units` of item (always by crafting, even if some are already in stock); the products go into the stock */
    static boolean fresh(Ctx c, Item item, int units) {
        List<Rec> rs = c.idx.get(item);
        if (rs == null || !c.reach.contains(item)) return false;
        c.path.add(item);
        try {
            for (Rec r : rs) {
                int mk = c.st.mark(), sm = c.steps.size();
                int crafts = (units + r.out() - 1) / r.out();
                if (craft(c, r, crafts, 0)) { c.st.add(item, crafts * r.out()); return true; }
                c.st.rollback(mk);
                while (c.steps.size() > sm) c.steps.remove(c.steps.size() - 1);
                if (c.budget < 0) return false;
            }
            return false;
        } finally { c.path.remove(item); }
    }

    /** craft `crafts` times one specific recipe (used for NBT results); the products are NOT booked into the stock */
    static boolean freshRec(Ctx c, Rec r, int crafts) { return craft(c, r, crafts, 0); }

    static boolean testRec(Ctx c, Rec r, int crafts) {
        c.reset();
        int mk = c.st.mark();
        boolean ok = freshRec(c, r, crafts);
        c.st.rollback(mk);
        return ok;
    }

    static int maxRec(Ctx c, Rec r, int cap) {
        if (!testRec(c, r, 1)) return 0;
        int lo = 1, hi = 2;
        while (hi <= cap && testRec(c, r, hi)) { lo = hi; hi *= 2; }
        if (hi > cap) hi = cap + 1;
        while (hi - lo > 1) { int mid = (lo + hi) >>> 1; if (testRec(c, r, mid)) lo = mid; else hi = mid; }
        return lo;
    }

    static boolean test(Ctx c, Item item, int units) {
        c.reset();
        int mk = c.st.mark();
        boolean ok = fresh(c, item, units);
        c.st.rollback(mk);
        return ok;
    }

    static int max(Ctx c, Item item, int cap) {
        if (!test(c, item, 1)) return 0;
        int lo = 1, hi = 2;
        while (hi <= cap && test(c, item, hi)) { lo = hi; hi *= 2; }
        if (hi > cap) hi = cap + 1;
        while (hi - lo > 1) {
            int mid = (lo + hi) >>> 1;
            if (test(c, item, mid)) lo = mid; else hi = mid;
        }
        return lo;
    }

    /** final stock minus base stock */
    static Map<Item, Integer> delta(Map<Item, Integer> base, Stock st) {
        Map<Item, Integer> d = new HashMap<>();
        Set<Item> keys = new HashSet<>(base.keySet());
        keys.addAll(st.m.keySet());
        for (Item i : keys) { int x = st.get(i) - base.getOrDefault(i, 0); if (x != 0) d.put(i, x); }
        return d;
    }

    private Planner() { }
}

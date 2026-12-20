package zaia.pipboy;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.Ingredient;
import net.minecraft.world.item.crafting.Recipe;
import net.minecraft.world.item.crafting.RecipeManager;
import net.minecraft.world.item.crafting.ShapedRecipe;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.Deque;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Full-screen recipe browser: every recipe of every mod (read straight from the recipe manager), search, recipes / uses of an item. Replaces the JEI screen. */
public class RecipeScreen extends Screen {
    private static RecipeManager cacheKey;
    /** an item plus its TACZ sub-type (each gun / ammo / attachment is one item with an id in its NBT) */
    record K(Item item, String sub) { }
    static K key(ItemStack s) {
        String sub = "";
        if (s.hasTag()) {
            ResourceLocation k = ForgeRegistries.ITEMS.getKey(s.getItem());
            if (k != null && k.getNamespace().equals("tacz")) for (String t : new String[]{"GunId", "AmmoId", "AttachmentId", "BlockId"}) if (s.getTag().contains(t)) { sub = s.getTag().getString(t); break; }
        }
        return new K(s.getItem(), sub);
    }
    private static Map<K, List<Recipe<?>>> made = new HashMap<>(), used = new HashMap<>();
    private static List<K> all = List.of();
    private static List<String> mods = List.of();
    private static Map<K, ItemStack> rep = new HashMap<>();
    private static boolean jeiList;
    /** JEI recipe layouts for the selected item and tab, plus both tab counts */
    private List<Object> jl = List.of();
    private final int[] jcount = new int[2];
    private void loadJei() {
        if (!Jei.ok() || sel == null) { jl = List.of(); return; }
        ItemStack st = stackOf(sel);
        jl = Jei.layouts(st, uses, 300);
    }
    private int listDrag = -1, recDrag = -1;
    private boolean giveMode;
    private int amt = 1;
    private final Ui.Btn[] amtBtn = new Ui.Btn[4];
    private static final int[] AMTS = {1, 8, 16, 64};
    private Ui.Btn giveBtn;

    private static ItemStack stackOf(K i) { ItemStack r = rep.get(i); return r != null ? r.copy() : i.item().getDefaultInstance(); }
    private int modIdx = -1; // -1 = every mod
    private Ui.Btn modBtn;

    private EditBox box;
    private List<K> view = List.of();
    private double lastMx;
    private int listScroll, recScroll, cols, rows, lx, ly, lw, rx, ry, rw, rh;
    private K sel;
    private boolean uses;
    private int tab1x, tab2x;
    private final Deque<K> back = new ArrayDeque<>();
    private ItemStack hover = ItemStack.EMPTY;

    public RecipeScreen() { super(Component.literal("RECIPES")); }

    private String autoQ;
    /** autotest: open with a search typed in and the first match picked */
    public static RecipeScreen search(String q) { RecipeScreen r = new RecipeScreen(); r.autoQ = q; return r; }
    /** autotest: how many TACZ sub-items have recipes, and recipes for the first one matching q */
    public static String debug(String q) {
        index();
        long tz = made.keySet().stream().filter(k -> !k.sub().isEmpty()).count();
        K hit = all.stream().filter(k -> k.sub().contains(q)).findFirst().orElse(null);
        return "TACZ sub-items with recipes=" + tz + ", '" + q + "' -> " + (hit == null ? "none" : hit.sub() + " recipes=" + made.getOrDefault(hit, List.of()).size() + " ingredients=" + made.getOrDefault(hit, List.of()).stream().mapToInt(r -> slots(r).size()).sum());
    }

    private static void index() {
        var mc = Minecraft.getInstance();
        if (mc.level == null) return;
        RecipeManager rm = mc.level.getRecipeManager();
        if (rm == cacheKey && (jeiList || !Jei.ok())) return;
        cacheKey = rm;
        made = new HashMap<>(); used = new HashMap<>(); rep = new HashMap<>();
        Set<K> items = new LinkedHashSet<>();
        for (Recipe<?> r : rm.getRecipes()) {
            try {
                ItemStack res = r.getResultItem(mc.level.registryAccess());
                if (res.isEmpty()) continue;
                K rk = key(res);
                if (res.hasTag()) { ItemStack c = res.copy(); c.setCount(1); rep.putIfAbsent(rk, c); }
                made.computeIfAbsent(rk, k -> new ArrayList<>()).add(r);
                items.add(rk);
                Set<K> seen = new LinkedHashSet<>();
                for (ItemStack[] opts : slots(r)) for (ItemStack s : opts) {
                    if (s.isEmpty()) continue;
                    K sk = key(s);
                    if (s.hasTag()) { ItemStack c = s.copy(); c.setCount(1); rep.putIfAbsent(sk, c); }
                    if (seen.add(sk)) used.computeIfAbsent(sk, k -> new ArrayList<>()).add(r);
                }
                items.addAll(seen);
            } catch (Throwable ignored) { }
        }
        if (Jei.ok()) {
            // the same item list JEI shows (NBT variants included), in JEI's order
            Set<K> j = new LinkedHashSet<>();
            for (ItemStack st : Jei.items()) { K k = key(st); if (st.hasTag()) { ItemStack c = st.copy(); c.setCount(1); rep.putIfAbsent(k, c); } j.add(k); }
            j.addAll(items);
            jeiList = true;
            all = new ArrayList<>(j);
            java.util.TreeSet<String> ms = new java.util.TreeSet<>();
            for (K i : all) ms.add(ns(i));
            List<String> ml = new ArrayList<>();
            if (ms.remove("minecraft")) ml.add("minecraft");
            ml.addAll(ms);
            mods = ml;
            return;
        }
        List<K> l = new ArrayList<>(items);
        // grouped by mod (minecraft first), inside a mod in registration order like JEI
        l.sort(Comparator.<K, String>comparing(i -> { String n = ns(i); return n.equals("minecraft") ? "" : n; }).thenComparingInt(i -> net.minecraft.core.registries.BuiltInRegistries.ITEM.getId(i.item())).thenComparing(K::sub));
        all = l;
        java.util.TreeSet<String> ms = new java.util.TreeSet<>();
        for (K i : l) ms.add(ns(i));
        List<String> ml = new ArrayList<>();
        if (ms.remove("minecraft")) ml.add("minecraft");
        ml.addAll(ms);
        mods = ml;
    }

    private static String ns(K i) { ResourceLocation k = ForgeRegistries.ITEMS.getKey(i.item()); return k == null ? "?" : k.getNamespace(); }

    /** ingredient slots with amounts (TACZ gun smith recipes keep theirs in getInputs) */
    private static final Map<Recipe<?>, List<ItemStack[]>> SLOTS = new java.util.WeakHashMap<>();
    static List<ItemStack[]> slots(Recipe<?> r) {
        return SLOTS.computeIfAbsent(r, x -> {
            List<Integer> counts = new ArrayList<>();
            List<Ingredient> ings = zaia.bench.Planner.ings(x, counts);
            List<ItemStack[]> out = new ArrayList<>();
            for (int i = 0; i < ings.size(); i++) {
                ItemStack[] o = ings.get(i).getItems();
                ItemStack[] c = new ItemStack[o.length];
                for (int j = 0; j < o.length; j++) { c[j] = o[j].copy(); if (counts.get(i) > 1) c[j].setCount(counts.get(i)); }
                out.add(c);
            }
            return out;
        });
    }

    private boolean cheats() { var p = minecraft.player; return p != null && (p.isCreative() || p.hasPermissions(2)); }

    private void give(K key, int n) {
        Item it = key.item();
        var p = minecraft.player;
        if (p == null || !cheats()) return;
        ItemStack st = stackOf(key);
        st.setCount(Math.max(1, Math.min(n, it.getMaxStackSize())));
        if (p.isCreative()) {
            var inv = p.getInventory();
            int slot = inv.getFreeSlot();
            if (slot < 0 || slot >= 36) return;
            inv.setItem(slot, st);
            minecraft.getConnection().send(new net.minecraft.network.protocol.game.ServerboundSetCreativeModeSlotPacket(slot < 9 ? 36 + slot : slot, st));
        } else {
            ResourceLocation k = ForgeRegistries.ITEMS.getKey(it);
            if (k != null) minecraft.getConnection().sendCommand("give @s " + k + (st.hasTag() ? st.getTag().toString() : "") + " " + st.getCount());
        }
        p.displayClientMessage(Component.literal("+" + st.getCount() + " " + st.getHoverName().getString()), true);
        if (false) {
        }
    }

    @Override
    protected void init() {
        index();
        int m = 8;
        lx = m; ly = 40; lw = Math.max(150, width * 52 / 100);
        rx = lx + lw + 8; ry = 40; rw = width - rx - m; rh = height - ry - m;
        cols = Math.max(1, (lw - 12) / 18);
        rows = Math.max(1, (height - ly - m - 4) / 18);
        box = new EditBox(font, lx + 5, 25, lw - 118, 12, Component.literal("search"));
        box.setBordered(false);
        box.setTextColor(Ui.G);
        modBtn = addRenderableWidget(new Ui.Btn(lx + lw - 106, 21, 106, 16, modText(), b -> cycleMod(1)));
        box.setHint(Component.literal("Search item / mod..."));
        box.setResponder(s -> { listScroll = 0; refilter(); });
        addRenderableWidget(box);
        if (cheats()) {
            for (int i = 0; i < 4; i++) {
                final int a = AMTS[i], k = i;
                amtBtn[i] = addRenderableWidget(new Ui.Btn(rx + k * 30, 21, 28, 16, amtText(a), b -> { amt = a; for (int j = 0; j < 4; j++) amtBtn[j].setMessage(amtText(AMTS[j])); }));
            }
            addRenderableWidget(new Ui.Btn(rx + 124, 21, 40, 16, Component.literal("GIVE"), b -> { if (sel != null) give(sel, amt); }));
            giveBtn = addRenderableWidget(new Ui.Btn(rx + 168, 21, Math.min(120, rw - 170), 16, giveText(), b -> { giveMode = !giveMode; b.setMessage(giveText()); }));
        }
        box.setFocused(false);
        if (autoQ != null) { box.setValue(autoQ); autoQ = null; }
        refilter();
        if (sel == null && !view.isEmpty() && !box.getValue().isEmpty()) select(view.get(0), false);
    }

    private Component amtText(int a) { return Component.literal(a == amt ? ">" + a + "<" : "" + a); }

    private Component giveText() { return Component.literal(giveMode ? "CLICK: GIVE" : "CLICK: RECIPE"); }

    private Component modText() { return Component.literal("MOD: " + (modIdx < 0 ? "all" : mods.get(modIdx))); }

    private void refilter() {
        String q = box == null ? "" : box.getValue().toLowerCase().trim();
        List<K> v = new ArrayList<>();
        String mf = modIdx < 0 || modIdx >= mods.size() ? null : mods.get(modIdx);
        for (K i : all) {
            if (mf != null && !ns(i).equals(mf)) continue;
            if (!q.isEmpty()) {
                ResourceLocation k = ForgeRegistries.ITEMS.getKey(i.item());
                String id = (k == null ? "" : k.toString()) + " " + i.sub();
                if (!id.contains(q) && !stackOf(i).getHoverName().getString().toLowerCase().contains(q)) continue;
            }
            v.add(i);
        }
        view = v;
    }

    private void select(K i, boolean pushBack) {
        if (i == null || i == sel) return;
        if (pushBack && sel != null) back.push(sel);
        sel = i;
        recScroll = 0;
        uses = !made.containsKey(i) && used.containsKey(i);
        if (Jei.ok()) { ItemStack st = stackOf(i); jcount[0] = Jei.count(st, false); jcount[1] = Jei.count(st, true); uses = jcount[0] == 0 && jcount[1] > 0; }
        loadJei();
    }

    private void cycleMod(int d) {
        int n = mods.size() + 1; // -1 = all
        modIdx = ((modIdx + 1 + d) % n + n) % n - 1;
        listScroll = 0;
        modBtn.setMessage(modText());
        refilter();
    }

    private List<Recipe<?>> recipes() {
        if (sel == null) return List.of();
        return (uses ? used : made).getOrDefault(sel, List.of());
    }

    @Override public boolean isPauseScreen() { return false; }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        lastMx = mx;
        renderBackground(g);
        Ui.panel(g, 4, 4, width - 8, height - 8);
        g.drawString(font, "RECIPES  (" + view.size() + " items)", 10, 9, Ui.G, false);
        String hint = "Click = recipes | R / U = recipes / uses | RMB, Backspace = back" + (cheats() ? " | middle click / GIVE = x" + amt : "") + " | / = search | Esc = close";
        int hx = 10 + font.width("RECIPES  (" + view.size() + " items)") + 14;
        hint = font.plainSubstrByWidth(hint, width - 12 - hx);
        g.drawString(font, hint, width - 12 - font.width(hint), 9, Ui.DIM, false);
        hover = ItemStack.EMPTY;
        if (cheats() && sel != null) g.drawString(font, "x" + Math.min(amt, sel.item().getMaxStackSize()) + " " + stackOf(sel).getHoverName().getString(), rx + 292, 25, Ui.G, false);
        // search box frame
        g.fill(lx + 2, 21, lx + lw - 110, 37, 0xFF06150A);
        g.renderOutline(lx + 2, 21, lw - 112, 16, box.isFocused() ? Ui.G : Ui.LINE);
        // item list + scrollbar
        g.renderOutline(lx - 1, ly - 1, lw + 2, rows * 18 + 6, Ui.LINE);
        {
            int maxRow = maxListRow(), sx = lx + lw - 5, th = rows * 18;
            g.fill(sx, ly + 1, sx + 4, ly + 1 + th, 0xFF06150A);
            int hh = Math.max(10, maxRow == 0 ? th : th * rows / (maxRow + rows));
            int yy = ly + 1 + (maxRow == 0 ? 0 : (th - hh) * listScroll / maxRow);
            g.fill(sx, yy, sx + 4, yy + hh, Ui.G);
        }
        int start = listScroll * cols;
        for (int r = 0; r < rows; r++) for (int c = 0; c < cols; c++) {
            int idx = start + r * cols + c;
            if (idx >= view.size()) break;
            K it = view.get(idx);
            int x = lx + 2 + c * 18, y = ly + 2 + r * 18;
            if (it == sel) g.fill(x - 1, y - 1, x + 17, y + 17, 0x803CF06A);
            ItemStack st = stackOf(it);
            g.renderItem(st, x, y);
            if (mx >= x && mx < x + 18 && my >= y && my < y + 18) { hover = st; g.fill(x, y, x + 16, y + 16, 0x40FFFFFF); }
        }
        // right: header + recipes
        if (sel == null) {
            g.drawString(font, "Pick an item on the left.", rx + 4, ry + 4, Ui.DIM, false);
            g.drawString(font, "Every recipe in the pack is listed: crafting, smelting,", rx + 4, ry + 20, Ui.DIM, false);
            g.drawString(font, "machines of other mods, anything in the recipe manager.", rx + 4, ry + 32, Ui.DIM, false);
        } else {
            ItemStack ss = stackOf(sel);
            g.renderItem(ss, rx + 2, ry);
            g.drawString(font, font.plainSubstrByWidth(ss.getHoverName().getString(), rw - 150), rx + 22, ry + 4, Ui.G, false);
            boolean j = Jei.ok();
            String t1 = "RECIPES (" + (j ? jcount[0] : made.getOrDefault(sel, List.of()).size()) + ")", t2 = "USES (" + (j ? jcount[1] : used.getOrDefault(sel, List.of()).size()) + ")";
            int w2 = font.width(t2) + 10, w1 = font.width(t1) + 10;
            tab2x = rx + rw - w2 - 2;
            tab1x = tab2x - w1 - 6;
            Ui.tab(g, font, t1, tab1x, ry + 4, !uses);
            Ui.tab(g, font, t2, tab2x, ry + 4, uses);
            Ui.line(g, rx, ry + 18, rx + rw);
            if (j) renderJei(g, mx, my);
            else {
            List<Recipe<?>> rs = recipes();
            long t = System.currentTimeMillis() / 1000;
            g.enableScissor(rx, ry + 20, rx + rw, ry + rh);
            int[][] pos = layout(rs);
            for (int i = 0; i < rs.size(); i++) card(g, rs.get(i), rx + pos[i][0], ry + 22 - recScroll + pos[i][1], mx, my, t);
            g.disableScissor();
            if (rs.isEmpty()) g.drawString(font, uses ? "Not used in any recipe." : "No recipe makes this.", rx + 4, ry + 26, Ui.DIM, false);
            }
            // recipe scrollbar
            int max = Math.max(0, totalHeight() - (rh - 24)), sx = rx + rw - 4, th = rh - 22;
            if (max > 0) {
                g.fill(sx, ry + 20, sx + 4, ry + 20 + th, 0xFF06150A);
                int hh = Math.max(10, th * th / (th + max));
                g.fill(sx, ry + 20 + (th - hh) * recScroll / max, sx + 4, ry + 20 + (th - hh) * recScroll / max + hh, Ui.G);
            }
        }
        super.render(g, mx, my, pt);
        if (!hover.isEmpty() && !hoverFromJei) g.renderTooltip(font, hover, mx, my);
        hoverFromJei = false;
    }

    private static final int CARD_MIN = 200;
    private int cw = CARD_MIN;

    /** cards flow in as many columns as fit; each row is as tall as its tallest card. returns {x, y} per card and sets cw */
    private int[][] layout(List<Recipe<?>> rs) {
        int n = Math.max(1, (rw - 4 + 6) / (CARD_MIN + 6));
        cw = (rw - 4 - (n - 1) * 6) / n;
        int[][] pos = new int[rs.size()][];
        int y = 0;
        for (int i = 0; i < rs.size(); i += n) {
            int rowH = 0;
            for (int j = i; j < Math.min(rs.size(), i + n); j++) { pos[j] = new int[]{(j - i) * (cw + 6), y}; rowH = Math.max(rowH, cardH(rs.get(j))); }
            y += rowH + 6;
        }
        return pos;
    }

    /** JEI layouts flow in columns like the vanilla cards; JEI draws each one */
    private Object jeiHover;
    private int[][] jeiLayout() {
        int[][] pos = new int[jl.size()][];
        int x = 0, y = 0, rowH = 0, avail = rw - 10;
        for (int i = 0; i < jl.size(); i++) {
            int w = Math.max(Jei.w(jl.get(i)), font.width(Jei.title(jl.get(i)))) + 8, h = Jei.h(jl.get(i)) + 18;
            if (x > 0 && x + w > avail) { x = 0; y += rowH + 6; rowH = 0; }
            pos[i] = new int[]{x, y, w, h};
            x += w + 6; rowH = Math.max(rowH, h);
        }
        return pos;
    }
    private void renderJei(GuiGraphics g, int mx, int my) {
        int[][] pos = jeiLayout();
        jeiHover = null;
        g.enableScissor(rx, ry + 20, rx + rw, ry + rh);
        for (int i = 0; i < jl.size(); i++) {
            int x = rx + pos[i][0], y = ry + 22 - recScroll + pos[i][1];
            if (y + pos[i][3] < ry + 20 || y > ry + rh) continue;
            g.fill(x, y, x + pos[i][2], y + pos[i][3], 0xFF06150A);
            g.renderOutline(x, y, pos[i][2], pos[i][3], Ui.LINE);
            g.drawString(font, font.plainSubstrByWidth(Jei.title(jl.get(i)).toUpperCase(), pos[i][2] - 6), x + 4, y + 3, Ui.DIM, false);
            Jei.draw(jl.get(i), g, x + 4 + Jei.padX(jl.get(i)), y + 14 + Jei.padY(jl.get(i)), mx, my);
            if (mx >= x && mx < x + pos[i][2] && my >= y && my < y + pos[i][3] && my > ry + 20 && my < ry + rh) jeiHover = jl.get(i);
        }
        g.disableScissor();
        if (jeiHover != null) { hover = Jei.under(jeiHover, mx, my); Jei.overlays(jeiHover, g, mx, my); if (!hover.isEmpty()) hoverFromJei = true; }
        if (jl.isEmpty()) g.drawString(font, uses ? "Not used in any recipe." : "No recipe makes this.", rx + 4, ry + 26, Ui.DIM, false);
    }
    private boolean hoverFromJei;

    private int maxListRow() { return Math.max(0, (view.size() + cols - 1) / cols - rows); }

    private int totalHeight() {
        if (Jei.ok()) { int[][] p = jeiLayout(); int h = 0; for (int[] q : p) h = Math.max(h, q[1] + q[3] + 6); return h; }
        List<Recipe<?>> rs = recipes();
        int[][] pos = layout(rs);
        int h = 0;
        for (int i = 0; i < rs.size(); i++) h = Math.max(h, pos[i][1] + cardH(rs.get(i)) + 6);
        return h;
    }

    private static int[] dims(Recipe<?> r) {
        int n = slots(r).size();
        if (r instanceof ShapedRecipe s) return new int[]{s.getWidth(), s.getHeight()};
        int c = Math.min(Math.max(n, 1), 4);
        return new int[]{c, Math.max(1, (n + c - 1) / c)};
    }

    private static int cardH(Recipe<?> r) { return Math.max(1, dims(r)[1]) * 18 + 14; }

    private int card(GuiGraphics g, Recipe<?> r, int x, int y, int mx, int my, long t) {
        int h = cardH(r);
        if (y + h < ry + 20 || y > ry + rh) return h;
        g.renderOutline(x, y, cw, h, Ui.LINE);
        ResourceLocation type = ForgeRegistries.RECIPE_TYPES.getKey(r.getType());
        String name = type == null ? "?" : (type.getNamespace().equals("minecraft") ? type.getPath() : type.getNamespace() + ": " + type.getPath());
        g.drawString(font, name.replace('_', ' ').toUpperCase(), x + 4, y + 3, Ui.DIM, false);
        int[] d = dims(r);
        var ings = slots(r);
        for (int i = 0; i < ings.size(); i++) {
            int cx = x + 4 + (i % d[0]) * 18, cy = y + 13 + (i / d[0]) * 18;
            g.fill(cx, cy, cx + 17, cy + 17, 0x40103018);
            ItemStack[] opts = ings.get(i);
            if (opts.length == 0) continue;
            ItemStack s = opts[(int) (t % opts.length)];
            g.renderItem(s, cx + 1, cy + 1);
            g.renderItemDecorations(font, s, cx + 1, cy + 1);
            if (opts.length > 1) g.drawString(font, "*", cx + 11, cy + 9, Ui.G, false);
            if (mx >= cx && mx < cx + 17 && my >= cy && my < cy + 17 && my > ry + 20) hover = s;
        }
        int ax = x + 4 + d[0] * 18 + 10;
        int ay = y + 13 + (d[1] * 18) / 2 - 4;
        g.drawString(font, "->", ax, ay, Ui.G, false);
        ItemStack res = r.getResultItem(minecraft.level.registryAccess());
        int rxp = ax + 20, ryp = y + 13 + (d[1] * 18) / 2 - 9;
        g.fill(rxp, ryp, rxp + 18, ryp + 18, 0x6040A050);
        g.renderItem(res, rxp + 1, ryp + 1);
        g.renderItemDecorations(font, res, rxp + 1, ryp + 1);
        if (mx >= rxp && mx < rxp + 18 && my >= ryp && my < ryp + 18 && my > ry + 20) hover = res;
        return h;
    }

    private ItemStack at(double mx, double my) {
        // same hit test as render, for clicks
        return hover;
    }

    private void dragTo(double my) {
        if (listDrag >= 0) { int th = rows * 18, mr = maxListRow(); listScroll = (int) Math.max(0, Math.min(mr, Math.round((my - ly) / th * mr))); }
        if (recDrag >= 0) { int th = rh - 22, max = Math.max(0, totalHeight() - (rh - 24)); recScroll = (int) Math.max(0, Math.min(max, (my - ry - 20) / th * max)); }
    }
    @Override public boolean mouseDragged(double mx, double my, int b, double dx, double dy) {
        if (listDrag >= 0 || recDrag >= 0) { dragTo(my); return true; }
        return super.mouseDragged(mx, my, b, dx, dy);
    }
    @Override public boolean mouseReleased(double mx, double my, int b) { listDrag = recDrag = -1; return super.mouseReleased(mx, my, b); }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        if (button == 0 && mx >= lx + lw - 6 && mx < lx + lw && my >= ly && my < ly + rows * 18) { listDrag = 1; dragTo(my); return true; }
        if (button == 0 && sel != null && mx >= rx + rw - 5 && mx < rx + rw && my >= ry + 20 && my < ry + rh) { recDrag = 1; dragTo(my); return true; }
        boolean hit = super.mouseClicked(mx, my, button);
        if (box.isMouseOver(mx, my)) setFocused(box);
        else { box.setFocused(false); setFocused(null); }
        if (hit) return true;
        if (button == 1 && modBtn.isMouseOver(mx, my)) { cycleMod(-1); return true; }
        if (button == 1) {
            if (giveMode && !hover.isEmpty()) { select(key(hover), true); return true; }
            goBack();
            return true;
        }
        // tabs
        if (sel != null && my >= ry && my < ry + 16 && mx >= tab1x) {
            uses = mx >= tab2x;
            recScroll = 0;
            loadJei();
            return true;
        }
        if (!hover.isEmpty()) {
            if (button == 2) { give(key(hover), amt); return true; }
            if (giveMode && cheats()) { give(key(hover), hasShiftDown() ? 64 : amt); return true; }
            if (hasShiftDown() && cheats()) { give(key(hover), 64); return true; }
            select(key(hover), true);
            return true;
        }
        return false;
    }

    private void goBack() { if (!back.isEmpty()) { K k = back.pop(); sel = null; select(k, false); } }

    @Override
    public boolean mouseScrolled(double mx, double my, double d) {
        if (modBtn.isMouseOver(mx, my)) { cycleMod(d < 0 ? 1 : -1); return true; }
        if (mx < lx + lw + 4) {
            int maxRow = maxListRow();
            int step = (int) Math.signum(d) * 2;
            // wraps around: past the end goes back to the top and the other way
            if (step < 0 && listScroll >= maxRow) listScroll = 0;
            else if (step > 0 && listScroll <= 0) listScroll = maxRow;
            else listScroll = Math.max(0, Math.min(maxRow, listScroll - step));
        } else recScroll = Math.max(0, Math.min(Math.max(0, totalHeight() - (rh - 24)), recScroll - (int) Math.signum(d) * 24));
        return true;
    }

    @Override
    public boolean charTyped(char c, int mod) {
        if (!box.isFocused()) return true; // letters only go to the search box after you click it
        return super.charTyped(c, mod);
    }

    @Override
    public boolean keyPressed(int key, int sc, int mod) {
        if (box.isFocused() && (key == 256 || key == 257 || key == 335)) { box.setFocused(false); setFocused(null); return true; } // Esc / Enter leave the box
        if (!box.isFocused() && (key == 47 || (key == 70 && hasControlDown()))) { setFocused(box); box.setFocused(true); return true; } // / or Ctrl+F
        if (!box.isFocused() && !hover.isEmpty() && (key == 82 || key == 85)) { // R / U over an item, like JEI
            select(key(hover), true);
            uses = Jei.ok() ? key == 85 : key == 85 ? used.containsKey(sel) : made.containsKey(sel) || !used.containsKey(sel);
            recScroll = 0;
            loadJei();
            return true;
        }
        if (!box.isFocused() && (key == 268 || key == 266 || key == 267 || key == 269)) { // Home / PgUp / PgDn / End scroll the recipe panel (list when the mouse is over it)
            boolean list = lastMx < lx + lw + 4;
            int page = key == 266 ? -1 : key == 267 ? 1 : 0;
            if (list) {
                int maxRow = Math.max(0, (view.size() + cols - 1) / cols - rows);
                listScroll = key == 268 ? 0 : key == 269 ? maxRow : Math.max(0, Math.min(maxRow, listScroll + page * rows));
            } else {
                int max = Math.max(0, totalHeight() - (rh - 24));
                recScroll = key == 268 ? 0 : key == 269 ? max : Math.max(0, Math.min(max, recScroll + page * (rh - 40)));
            }
            return true;
        }
        if (key == 259 && !box.isFocused()) { goBack(); return true; } // BACKSPACE
        return super.keyPressed(key, sc, mod);
    }
}

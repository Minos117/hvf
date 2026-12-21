package zaia.bench;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.AbstractWidget;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraftforge.registries.ForgeRegistries;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Workbench screen: every craftable item (intermediate steps included), pick one, see the chain and craft it in one click. */
public class BenchScreen extends Screen {
    private static final int W = 330, H = 232, GY = 70, COLS = 8, ROWS = 8, CELL = 18;

    private static final int G = 0xFF3CF06A, DIM = 0xFF1F9A40, BG = 0xF4050D06, LINE = 0xFF1D5A2A, CELLBG = 0xFF06150A, RED = 0xFFFF5A4A, INK = 0xFF050D06;

    /** flat green-on-black button, same look as the Pip-Boy / VATS screens */
    private static final class PipBtn extends Button {
        boolean on;
        PipBtn(int x, int y, int w, int h, Component t, OnPress p) { super(x, y, w, h, t, p, DEFAULT_NARRATION); }
        @Override
        public void renderWidget(GuiGraphics g, int mx, int my, float pt) {
            boolean hot = isHoveredOrFocused() && active;
            int fg = !active ? LINE : on || hot ? INK : G;
            if (on || hot) g.fill(getX(), getY(), getX() + width, getY() + height, active ? G : LINE); else g.fill(getX(), getY(), getX() + width, getY() + height, CELLBG);
            g.renderOutline(getX(), getY(), width, height, active ? G : LINE);
            var f = net.minecraft.client.Minecraft.getInstance().font;
            g.drawString(f, getMessage(), getX() + (width - f.width(getMessage())) / 2, getY() + (height - 8) / 2, fg, false);
        }
    }

    private static final int[] AMT = {1, 8, 64};

    private record Entry(Item item, ItemStack stack, String name, ResourceLocation id, boolean can, int cat, int tab, int ord) { }
    /** a category button: ALL, TACZ gun smith recipes, one per creative tab (in creative order), Other */
    private record Cat(Component name, ItemStack icon) { }
    private final List<Cat> catList = new ArrayList<>();
    private int catPage;
    private static final int CAT_SLOTS = 14, CAT_PAGE = 12;

    /** creative tab position of each item (id + TACZ sub id), rebuilt when the screen opens */
    private static final java.util.Map<String, int[]> ORDER = new java.util.HashMap<>();
    private static final List<net.minecraft.world.item.CreativeModeTab> TABS = new ArrayList<>();
    private static Object builtLevel;
    static String sub(ItemStack s) {
        if (!s.hasTag()) return "";
        for (String t : new String[]{"GunId", "AmmoId", "AttachmentId", "BlockId"}) if (s.getTag().contains(t)) return s.getTag().getString(t);
        return "";
    }
    private static final List<String> TAB_FIRST = List.of("minecraft:combat", "minecraft:tools_and_utilities", "minecraft:ingredients", "minecraft:building_blocks", "minecraft:colored_blocks", "minecraft:natural_blocks", "minecraft:functional_blocks", "minecraft:redstone_blocks");
    private static final java.util.Set<String> TAB_SKIP = java.util.Set.of("minecraft:food_and_drinks", "minecraft:spawn_eggs", "minecraft:op_blocks");
    /** grouped by mod inside a tab: vanilla first, then mods A-Z */
    private static String modKey(Entry e) {
        var k = ForgeRegistries.ITEMS.getKey(e.item());
        String ns = k == null ? "~" : k.getNamespace();
        return (ns.equals("minecraft") ? "0" : "1") + ns;
    }
    private static String okey(ItemStack s) { return ForgeRegistries.ITEMS.getKey(s.getItem()) + "|" + sub(s); }
    private static void buildTabs() {
        ORDER.clear(); TABS.clear();
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.player == null || mc.level == null) return;
        try {
            net.minecraft.world.item.CreativeModeTabs.tryRebuildTabContents(mc.player.connection.enabledFeatures(),
                    mc.options.operatorItemsTab().get() && mc.player.canUseGameMasterBlocks(), mc.level.registryAccess());
        } catch (Throwable ignored) { }
        // order: weapons and gear first, then materials and building; food (cooking station), spawn eggs and op blocks have no category here; mod tabs follow in creative order
        var reg = net.minecraft.core.registries.BuiltInRegistries.CREATIVE_MODE_TAB;
        List<net.minecraft.world.item.CreativeModeTab> ordered = new ArrayList<>();
        for (var tab : net.minecraft.world.item.CreativeModeTabs.tabs()) {
            if (tab.getType() != net.minecraft.world.item.CreativeModeTab.Type.CATEGORY) continue;
            var key = reg.getKey(tab);
            if (key != null && TAB_SKIP.contains(key.toString())) continue;
            ordered.add(tab);
        }
        ordered.sort(Comparator.comparingInt(t -> { var key = reg.getKey(t); int r = key == null ? -1 : TAB_FIRST.indexOf(key.toString()); return r < 0 ? 100 : r; }));
        for (var tab : ordered) {
            int ti = TABS.size(), o = 0;
            boolean any = false;
            try {
                for (ItemStack st : tab.getDisplayItems()) { any = true; ORDER.putIfAbsent(okey(st), new int[]{ti, o}); ORDER.putIfAbsent(ForgeRegistries.ITEMS.getKey(st.getItem()) + "|", new int[]{ti, o}); o++; }
            } catch (Throwable ignored) { }
            TABS.add(tab);
            if (!any) continue;
        }
    }
    private static boolean taczRecipe(ResourceLocation id, ItemStack st) {
        var k = ForgeRegistries.ITEMS.getKey(st.getItem());
        if (k != null && k.getNamespace().equals("tacz")) return true;
        ResourceLocation rid = Service.recipeOf(id);
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (rid == null || mc.level == null) return false;
        return mc.level.getRecipeManager().byKey(rid).map(r -> { var t = ForgeRegistries.RECIPE_TYPES.getKey(r.getType()); return t != null && t.getNamespace().equals("tacz"); }).orElse(false);
    }

    final BlockPos origin;
    private final boolean pip, cook;
    private final int radius;
    private final List<Entry> all = new ArrayList<>(), view = new ArrayList<>();
    private EditBox box;
    private PipBtn craftBtn;
    private final List<PipBtn> amts = new ArrayList<>();
    private int left, top, scroll, amount = 1;
    private Entry sel;
    private boolean showAll;
    private int catSel;
    private final List<PipBtn> cats = new ArrayList<>();
    /** category index shown on button slot i: -1 hidden, -2 previous page, -3 next page */
    private int catAt(int i) {
        int n = catList.size();
        if (n <= CAT_SLOTS) return i < n ? i : -1;
        int pages = (n + CAT_PAGE - 1) / CAT_PAGE;
        if (i == CAT_PAGE) return catPage > 0 ? -2 : -1;
        if (i == CAT_PAGE + 1) return catPage < pages - 1 ? -3 : -1;
        int c = catPage * CAT_PAGE + i;
        return c < n ? c : -1;
    }
    private void clickCat(int i) {
        int c = catAt(i);
        if (c == -2) catPage--; else if (c == -3) catPage++;
        else if (c >= 0) { catSel = c; refilter(); }
    }
    private static ItemStack tz() {
        Item gun = ForgeRegistries.ITEMS.getValue(new ResourceLocation("tacz", "gun_smith_table"));
        return gun == null || gun == Items.AIR ? new ItemStack(Items.CROSSBOW) : new ItemStack(gun);
    }
    private PipBtn allBtn;
    private Net.Detail detail;

    private static String titleKey(BlockPos o) {
        var lv = net.minecraft.client.Minecraft.getInstance().level;
        int k = lv != null && lv.getBlockState(o).getBlock() instanceof BenchBlock b ? b.kind : 0;
        return k == 0 ? "gui.zaiabench.title" : "gui.zaiabench.title." + k;
    }

    BenchScreen(BlockPos origin, int radius, List<ResourceLocation> ids, List<ResourceLocation> others, boolean pip, boolean cook) {
        super(Component.translatable(cook ? "gui.zaiabench.cook.title" : titleKey(origin)));
        var lv = net.minecraft.client.Minecraft.getInstance().level;
        if (builtLevel != lv) { ORDER.clear(); TABS.clear(); builtLevel = lv; }      // the creative-tab order is rebuilt once per world, not on every open (that rebuild is slow with many mods)
        this.cook = cook;
        this.pip = pip;
        this.origin = origin;
        this.radius = radius;
        fill(ids, others);
    }

    @Override public boolean isPauseScreen() { return false; }

    private void fill(List<ResourceLocation> ids, List<ResourceLocation> others) {
        all.clear();
        if (ORDER.isEmpty()) buildTabs();
        // categories: ALL, TACZ, creative tabs that have something, Other
        catList.clear();
        catList.add(new Cat(Component.literal("ALL"), ItemStack.EMPTY));
        java.util.Map<Integer, Integer> tabCat = new java.util.TreeMap<>();
        List<Object[]> raw = new ArrayList<>();
        boolean tacz = false, other = false;
        for (int k = 0; k < 2; k++) {
            for (ResourceLocation rl : k == 0 ? ids : others) {
                ItemStack st = stackOf(rl);
                if (st.isEmpty()) continue;
                int[] o = ORDER.getOrDefault(okey(st), ORDER.get(ForgeRegistries.ITEMS.getKey(st.getItem()) + "|"));
                boolean tz = taczRecipe(rl, st);
                tacz |= tz;
                if (o != null) tabCat.put(o[0], 0); else if (!tz) other = true;
                raw.add(new Object[]{rl, st, k == 0, o, tz});
            }
        }
        int taczCat = -1, otherCat = -1;
        if (tacz) { taczCat = catList.size(); catList.add(new Cat(Component.literal("TACZ Gun Smith"), tz())); }
        for (var en : tabCat.entrySet()) { en.setValue(catList.size()); var t = TABS.get(en.getKey()); catList.add(new Cat(t.getDisplayName(), t.getIconItem())); }
        if (other) { otherCat = catList.size(); catList.add(new Cat(Component.literal("Other"), new ItemStack(Items.STICK))); }
        for (Object[] r : raw) {
            ItemStack st = (ItemStack) r[1]; int[] o = (int[]) r[3]; boolean tz = (Boolean) r[4];
            int cat = tz ? taczCat : o != null ? tabCat.get(o[0]) : otherCat;
            all.add(new Entry(st.getItem(), st, st.getHoverName().getString(), (ResourceLocation) r[0], (Boolean) r[2], cat, o == null ? 9999 : o[0], o == null ? 0 : o[1]));
        }
        if (catSel >= catList.size()) catSel = 0;
        // creative order: tab by tab, inside a tab as the creative menu shows it; items in no tab last by name
        all.sort(Comparator.comparingInt(Entry::tab).thenComparing(BenchScreen::modKey).thenComparingInt(Entry::ord).thenComparing(e -> e.name().toLowerCase()));
        if (sel != null) { ResourceLocation k = sel.id(); sel = all.stream().filter(e -> e.id().equals(k)).findFirst().orElse(null); }
        refilter();
    }

    void setItems(List<ResourceLocation> ids, List<ResourceLocation> others) {
        fill(ids, others);
        if (sel != null) query(); else detail = null;
    }

    void setDetail(Net.Detail d) {
        if (sel != null && sel.id().equals(d.id())) detail = d;
        if (craftBtn != null) craftBtn.active = detail != null && detail.units() > 0;
    }

    private void refilter() {
        String q = box == null ? "" : box.getValue().trim().toLowerCase();
        view.clear();
        for (Entry e : all) if ((showAll || e.can()) && (catSel == 0 || e.cat() == catSel) && (q.isEmpty() || e.name().toLowerCase().contains(q) || e.id().toString().contains(q))) view.add(e);
        scroll = 0;
    }

    @Override
    protected void init() {
        left = (width - W) / 2; top = (height - H) / 2;
        box = new EditBox(font, left + 12, top + 22, 140, 10, Component.empty());
        box.setBordered(false);
        box.setTextColor(G);
        box.setHint(Component.translatable("gui.zaiabench.search"));
        box.setMaxLength(40);
        box.setResponder(s -> refilter());
        addRenderableWidget(box);
        setInitialFocus(box);
        allBtn = new PipBtn(left + W - 9 - 120, top + 3, 120, 12, Component.translatable(showAll ? "gui.zaiabench.only" : "gui.zaiabench.all"), b -> { showAll = !showAll; b.setMessage(Component.translatable(showAll ? "gui.zaiabench.only" : "gui.zaiabench.all")); refilter(); });
        addRenderableWidget(allBtn);
        if (cook) addRenderableWidget(new PipBtn(left + 122, top + 3, 76, 12, Component.translatable("gui.zaiabench.tab.auto"), b -> Net.CH.sendToServer(new Net.Tab(origin, true))));
        cats.clear();
        for (int i = 0; i < (cook ? 0 : CAT_SLOTS); i++) {
            final int ci = i;
            PipBtn t = new PipBtn(left + 9 + (i % 7) * 21, top + 36 + (i / 7) * 17, 20, 16, Component.empty(), b -> clickCat(ci));
            cats.add(t);
            addRenderableWidget(t);
        }
        int x0 = left + 168, y = top + 42;
        int[] vals = {1, 8, 64, -1};
        String[] txt = {"1", "8", "64", null};
        amts.clear();
        for (int i = 0; i < 4; i++) {
            final int v = vals[i];
            Component label = txt[i] == null ? Component.translatable("gui.zaiabench.max") : Component.literal(txt[i]);
            PipBtn bt = new PipBtn(x0 + i * 36, y, 34, 14, label, b -> { amount = v; if (sel != null) query(); });
            amts.add(bt);
            addRenderableWidget(bt);
        }
        craftBtn = new PipBtn(x0, top + 60, 144, 18, Component.translatable("gui.zaiabench.craft"), b -> {
            if (sel != null) Net.CH.sendToServer(new Net.Craft(origin, sel.id(), amount));
        });
        addRenderableWidget(craftBtn);
        craftBtn.active = detail != null && detail.units() > 0;
    }

    private void query() {
        if (sel != null) Net.CH.sendToServer(new Net.Query(origin, sel.id(), amount));
    }

    private int maxScroll() { return Math.max(0, (view.size() + COLS - 1) / COLS - ROWS); }

    private Entry cellAt(double mx, double my) {
        int c = (int) Math.floor((mx - (left + 9)) / CELL), r = (int) Math.floor((my - (top + GY)) / CELL);
        if (mx < left + 9 || my < top + GY || c < 0 || c >= COLS || r < 0 || r >= ROWS) return null;
        int i = (scroll + r) * COLS + c;
        return i < view.size() ? view.get(i) : null;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        if (super.mouseClicked(mx, my, btn)) return true;
        if (pip && btn == 0 && my >= top + 4 && my < top + 17) {
            String[] names = {"STAT", "INV", "MAP", "CRAFT"};
            int tx = left + 9;
            for (int i = 0; i < names.length; i++) {
                int tw = font.width(names[i]) + 10;
                if (mx >= tx && mx < tx + tw) {
                    switch (i) {
                        case 0 -> minecraft.setScreen(new zaia.pipboy.PipStatScreen());
                        case 1 -> minecraft.setScreen(new zaia.pipboy.PipInventoryScreen());
                        case 2 -> minecraft.setScreen(new zaia.pipboy.PipMapScreen());
                        default -> { }
                    }
                    return true;
                }
                tx += tw + 8;
            }
        }
        Entry e = cellAt(mx, my);
        if (e != null && btn == 0) { sel = e; detail = null; craftBtn.active = false; query(); return true; }
        return false;
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double delta) {
        scroll = Mth.clamp(scroll - (int) Math.signum(delta), 0, maxScroll());
        return true;
    }

    private static String nm(ResourceLocation id) {
        ItemStack st = stackOf(id);
        return st.isEmpty() ? id.toString() : st.getHoverName().getString();
    }

    /** item id, or zaiarecipe:<ns>/<path> for a recipe with an NBT result (looked up in the client's recipe list) */
    static ItemStack stackOf(ResourceLocation id) {
        ResourceLocation rid = Service.recipeOf(id);
        if (rid == null) { Item it = ForgeRegistries.ITEMS.getValue(id); return it == null || it == Items.AIR ? ItemStack.EMPTY : new ItemStack(it); }
        var mc = net.minecraft.client.Minecraft.getInstance();
        if (mc.level == null) return ItemStack.EMPTY;
        return mc.level.getRecipeManager().byKey(rid).map(r -> r.getResultItem(mc.level.registryAccess()).copy()).orElse(ItemStack.EMPTY);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        g.fill(left, top, left + W, top + H, BG);
        for (int yy = top + 2; yy < top + H - 1; yy += 3) g.fill(left + 1, yy, left + W - 1, yy + 1, 0x14000000);
        g.renderOutline(left, top, W, H, LINE);
        if (pip) {
            int tx = left + 9;
            String[] names = {"STAT", "INV", "MAP", "CRAFT"};
            for (int i = 0; i < names.length; i++) {
                int tw = font.width(names[i]) + 10;
                if (i == 3) { g.fill(tx, top + 5, tx + tw, top + 16, G); g.drawString(font, names[i], tx + 5, top + 7, INK, false); }
                else g.drawString(font, names[i], tx + 5, top + 7, DIM, false);
                tx += tw + 8;
            }
        } else g.drawString(font, title.getString().toUpperCase(), left + 9, top + 7, G, false);
        Ui_line(g, left + 6, top + 16, left + W - 6);
        g.fill(left + 9, top + 19, left + 9 + 148, top + 33, CELLBG);
        g.renderOutline(left + 9, top + 19, 148, 14, box.isFocused() ? G : LINE);
        for (int i = 0; i < cats.size(); i++) {
            int c = catAt(i);
            var b = cats.get(i);
            b.visible = c != -1;
            b.on = c >= 0 && c == catSel;
            b.setMessage(c == 0 ? Component.literal("ALL") : c == -2 ? Component.literal("<") : c == -3 ? Component.literal(">") : Component.empty());
        }
        for (int i = 0; i < amts.size(); i++) amts.get(i).on = i == 3 ? amount < 0 : amount == AMT[i];
        if (cook) CookStatus.draw(g, font, origin, left + 9, top + 38, 148, pt, G, LINE, G);
        int gx = left + 9, gy = top + GY;
        g.renderOutline(gx - 1, gy - 1, COLS * CELL + 2, ROWS * CELL + 2, LINE);
        Entry hover = null;
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                int i = (scroll + r) * COLS + c;
                int x = gx + c * CELL, y = gy + r * CELL;
                boolean over = mx >= x && mx < x + CELL && my >= y && my < y + CELL;
                Entry e = i < view.size() ? view.get(i) : null;
                g.fill(x, y, x + CELL - 1, y + CELL - 1, e != null && e == sel ? LINE : CELLBG);
                if (e != null && e == sel) g.renderOutline(x, y, CELL - 1, CELL - 1, G);
                else if (e != null && over) g.renderOutline(x, y, CELL - 1, CELL - 1, DIM);
                if (e != null) { g.renderItem(e.stack(), x + 1, y + 1); if (!e.can()) g.fill(x + 1, y + 1, x + CELL - 2, y + CELL - 2, 0xB0050D06); if (over) hover = e; }
            }
        }
        int ms = maxScroll();
        int tx = gx + COLS * CELL + 3, th = ROWS * CELL;
        g.fill(tx, gy, tx + 4, gy + th, CELLBG);
        g.renderOutline(tx - 1, gy - 1, 6, th + 2, LINE);
        if (ms > 0) {
            int h = Math.max(12, th * ROWS / ((view.size() + COLS - 1) / COLS));
            int y = gy + (th - h) * scroll / ms;
            g.fill(tx, y, tx + 4, y + h, G);
        }
        if (view.isEmpty()) g.drawString(font, Component.translatable("gui.zaiabench.empty"), gx + 4, gy + 4, DIM, false);

        int x0 = left + 168, y0 = top + 20;
        if (sel != null) {
            g.renderItem(sel.stack(), x0, y0 - 4);
            g.drawString(font, font.plainSubstrByWidth(sel.name(), 124), x0 + 20, y0, G, false);
        }
        super.render(g, mx, my, pt);
        for (int i = 0; i < cats.size(); i++) { int c = catAt(i); if (c <= 0) continue; var t = cats.get(i); g.pose().pushPose(); g.pose().translate(t.getX() + 3, t.getY() + 1, 0); g.pose().scale(0.875f, 0.875f, 1f); g.renderItem(catList.get(c).icon(), 0, 0); g.pose().popPose(); }
        if (sel == null) g.drawWordWrap(font, Component.translatable("gui.zaiabench.hint", radius), x0, top + 88, 146, DIM);
        else renderInfo(g, x0, top + 84);
        for (int i = 0; i < cats.size(); i++) { int c = catAt(i); var t = cats.get(i); if (c >= 0 && mx >= t.getX() && mx < t.getX() + t.getWidth() && my >= t.getY() && my < t.getY() + t.getHeight()) g.renderTooltip(font, catList.get(c).name(), mx, my); }
        if (hover != null) g.renderTooltip(font, hover.stack(), mx, my);
    }

    private static void Ui_line(GuiGraphics g, int x1, int y, int x2) { g.fill(x1, y, x2, y + 1, LINE); }

    private void renderInfo(GuiGraphics g, int x, int y) {
        if (detail == null || !sel.id().equals(detail.id())) return;
        if (detail.units() <= 0) { g.drawString(font, Component.translatable("gui.zaiabench.none"), x, y, RED, false); return; }
        List<String> lines = new ArrayList<>();
        List<Boolean> head = new ArrayList<>();
        lines.add(Component.translatable("gui.zaiabench.make", detail.units(), detail.max()).getString()); head.add(true);
        lines.add(Component.translatable("gui.zaiabench.steps").getString()); head.add(true);
        for (Net.Cnt c : detail.steps()) { lines.add("> " + nm(c.id()) + " x" + c.n()); head.add(false); }
        lines.add(Component.translatable("gui.zaiabench.uses").getString()); head.add(true);
        for (Net.Cnt c : detail.uses()) { lines.add("- " + nm(c.id()) + " x" + c.n()); head.add(false); }
        if (!detail.extra().isEmpty()) {
            lines.add(Component.translatable("gui.zaiabench.extra").getString()); head.add(true);
            for (Net.Cnt c : detail.extra()) { lines.add("+ " + nm(c.id()) + " x" + c.n()); head.add(false); }
        }
        int max = (top + H - 6 - y) / 9;
        for (int i = 0; i < lines.size() && i < max; i++) {
            String l = i == max - 1 && lines.size() > max ? "..." : lines.get(i);
            g.drawString(font, font.plainSubstrByWidth(l, 148), x, y + i * 9, head.get(i) ? G : DIM, false);
        }
    }
}

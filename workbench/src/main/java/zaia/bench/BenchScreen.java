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
    private static final int W = 330, H = 232, GY = 54, COLS = 8, ROWS = 9, CELL = 18;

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

    private record Entry(Item item, ItemStack stack, String name, ResourceLocation id, boolean can) { }

    final BlockPos origin;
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
    private static final net.minecraft.world.item.Item[] CATICON = {null, Items.IRON_SWORD, Items.IRON_CHESTPLATE, Items.IRON_PICKAXE, Items.STONE, Items.BREAD, Items.REDSTONE};

    static int cat(Item it) {
        var k = ForgeRegistries.ITEMS.getKey(it);
        String path = k == null ? "" : k.getPath();
        if (it instanceof net.minecraft.world.item.SwordItem || it instanceof net.minecraft.world.item.ProjectileWeaponItem || it instanceof net.minecraft.world.item.TridentItem || (k != null && k.getNamespace().equals("tacz"))) return 1;
        if (it instanceof net.minecraft.world.item.ArmorItem || it instanceof net.minecraft.world.item.ShieldItem) return 2;
        if (it instanceof net.minecraft.world.item.DiggerItem || it instanceof net.minecraft.world.item.ShearsItem || it instanceof net.minecraft.world.item.FishingRodItem || it instanceof net.minecraft.world.item.FlintAndSteelItem || path.contains("hammer") || path.contains("wrench")) return 3;
        if (it.isEdible()) return 5;
        if (it instanceof net.minecraft.world.item.BlockItem) return 4;
        return 6;
    }
    private PipBtn allBtn;
    private Net.Detail detail;

    BenchScreen(BlockPos origin, int radius, List<ResourceLocation> ids, List<ResourceLocation> others) {
        super(Component.translatable("gui.zaiabench.title"));
        this.origin = origin;
        this.radius = radius;
        fill(ids, others);
    }

    @Override public boolean isPauseScreen() { return false; }

    private void fill(List<ResourceLocation> ids, List<ResourceLocation> others) {
        all.clear();
        for (int k = 0; k < 2; k++) {
            for (ResourceLocation rl : k == 0 ? ids : others) {
                Item it = ForgeRegistries.ITEMS.getValue(rl);
                if (it == null || it == Items.AIR) continue;
                all.add(new Entry(it, new ItemStack(it), it.getDescription().getString(), rl, k == 0));
            }
        }
        all.sort(Comparator.comparing((Entry e) -> !e.can()).thenComparing(e -> e.name().toLowerCase()));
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
        for (Entry e : all) if ((showAll || e.can()) && (catSel == 0 || cat(e.item()) == catSel) && (q.isEmpty() || e.name().toLowerCase().contains(q) || e.id().toString().contains(q))) view.add(e);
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
        cats.clear();
        for (int i = 0; i < 7; i++) {
            final int ci = i;
            PipBtn t = new PipBtn(left + 9 + i * 21, top + 36, 20, 16, i == 0 ? Component.literal("ALL") : Component.empty(), b -> { catSel = ci; refilter(); });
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
        Item it = ForgeRegistries.ITEMS.getValue(id);
        return it == null ? id.toString() : it.getDescription().getString();
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        g.fill(left, top, left + W, top + H, BG);
        for (int yy = top + 2; yy < top + H - 1; yy += 3) g.fill(left + 1, yy, left + W - 1, yy + 1, 0x14000000);
        g.renderOutline(left, top, W, H, LINE);
        g.drawString(font, title.getString().toUpperCase(), left + 9, top + 7, G, false);
        Ui_line(g, left + 6, top + 16, left + W - 6);
        g.fill(left + 9, top + 19, left + 9 + 148, top + 33, CELLBG);
        g.renderOutline(left + 9, top + 19, 148, 14, box.isFocused() ? G : LINE);
        for (int i = 0; i < cats.size(); i++) cats.get(i).on = i == catSel;
        for (int i = 0; i < amts.size(); i++) amts.get(i).on = i == 3 ? amount < 0 : amount == AMT[i];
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
        for (int i = 1; i < cats.size(); i++) { var t = cats.get(i); g.pose().pushPose(); g.pose().translate(t.getX() + 3, t.getY() + 1, 0); g.pose().scale(0.875f, 0.875f, 1f); g.renderItem(new ItemStack(CATICON[i]), 0, 0); g.pose().popPose(); }
        if (sel == null) g.drawWordWrap(font, Component.translatable("gui.zaiabench.hint", radius), x0, top + 88, 146, DIM);
        else renderInfo(g, x0, top + 84);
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

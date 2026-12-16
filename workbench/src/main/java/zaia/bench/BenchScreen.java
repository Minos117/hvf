package zaia.bench;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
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
    private static final int W = 330, H = 214, COLS = 8, ROWS = 9, CELL = 18;

    private record Entry(Item item, ItemStack stack, String name, ResourceLocation id) { }

    final BlockPos origin;
    private final int radius;
    private final List<Entry> all = new ArrayList<>(), view = new ArrayList<>();
    private EditBox box;
    private Button craftBtn;
    private int left, top, scroll, amount = 1;
    private Entry sel;
    private Net.Detail detail;

    BenchScreen(BlockPos origin, int radius, List<ResourceLocation> ids) {
        super(Component.translatable("gui.zaiabench.title"));
        this.origin = origin;
        this.radius = radius;
        fill(ids);
    }

    @Override public boolean isPauseScreen() { return false; }

    private void fill(List<ResourceLocation> ids) {
        all.clear();
        for (ResourceLocation rl : ids) {
            Item it = ForgeRegistries.ITEMS.getValue(rl);
            if (it == null || it == Items.AIR) continue;
            all.add(new Entry(it, new ItemStack(it), it.getDescription().getString(), rl));
        }
        all.sort(Comparator.comparing(e -> e.name().toLowerCase()));
        if (sel != null) { ResourceLocation k = sel.id(); sel = all.stream().filter(e -> e.id().equals(k)).findFirst().orElse(null); }
        refilter();
    }

    void setItems(List<ResourceLocation> ids) {
        fill(ids);
        if (sel != null) query(); else detail = null;
    }

    void setDetail(Net.Detail d) {
        if (sel != null && sel.id().equals(d.id())) detail = d;
        if (craftBtn != null) craftBtn.active = detail != null && detail.units() > 0;
    }

    private void refilter() {
        String q = box == null ? "" : box.getValue().trim().toLowerCase();
        view.clear();
        for (Entry e : all) if (q.isEmpty() || e.name().toLowerCase().contains(q) || e.id().toString().contains(q)) view.add(e);
        scroll = 0;
    }

    @Override
    protected void init() {
        left = (width - W) / 2; top = (height - H) / 2;
        box = new EditBox(font, left + 9, top + 19, 146, 12, Component.empty());
        box.setHint(Component.translatable("gui.zaiabench.search"));
        box.setMaxLength(40);
        box.setResponder(s -> refilter());
        addRenderableWidget(box);
        setInitialFocus(box);
        int x0 = left + 168, y = top + 42;
        int[] vals = {1, 8, 64, -1};
        String[] txt = {"1", "8", "64", null};
        for (int i = 0; i < 4; i++) {
            final int v = vals[i];
            Component label = txt[i] == null ? Component.translatable("gui.zaiabench.max") : Component.literal(txt[i]);
            addRenderableWidget(Button.builder(label, b -> { amount = v; if (sel != null) query(); }).bounds(x0 + i * 36, y, 34, 14).build());
        }
        craftBtn = addRenderableWidget(Button.builder(Component.translatable("gui.zaiabench.craft"), b -> {
            if (sel != null) Net.CH.sendToServer(new Net.Craft(origin, sel.id(), amount));
        }).bounds(x0, top + 60, 144, 18).build());
        craftBtn.active = detail != null && detail.units() > 0;
    }

    private void query() {
        if (sel != null) Net.CH.sendToServer(new Net.Query(origin, sel.id(), amount));
    }

    private int maxScroll() { return Math.max(0, (view.size() + COLS - 1) / COLS - ROWS); }

    private Entry cellAt(double mx, double my) {
        int c = (int) Math.floor((mx - (left + 9)) / CELL), r = (int) Math.floor((my - (top + 36)) / CELL);
        if (mx < left + 9 || my < top + 36 || c < 0 || c >= COLS || r < 0 || r >= ROWS) return null;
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
        g.fill(left - 2, top - 2, left + W + 2, top + H + 2, 0xFF101010);
        g.fill(left, top, left + W, top + H, 0xFF2B2B2B);
        g.drawString(font, title, left + 9, top + 6, 0xFFE0C070, false);
        int gx = left + 9, gy = top + 36;
        g.fill(gx - 1, gy - 1, gx + COLS * CELL + 1, gy + ROWS * CELL + 1, 0xFF101010);
        Entry hover = null;
        for (int r = 0; r < ROWS; r++) {
            for (int c = 0; c < COLS; c++) {
                int i = (scroll + r) * COLS + c;
                int x = gx + c * CELL, y = gy + r * CELL;
                boolean over = mx >= x && mx < x + CELL && my >= y && my < y + CELL;
                Entry e = i < view.size() ? view.get(i) : null;
                int bg = e != null && e == sel ? 0xFF5E7B2A : over && e != null ? 0xFF4A4A4A : 0xFF1E1E1E;
                g.fill(x, y, x + CELL - 1, y + CELL - 1, bg);
                if (e != null) { g.renderItem(e.stack(), x + 1, y + 1); if (over) hover = e; }
            }
        }
        int ms = maxScroll();
        int tx = gx + COLS * CELL + 3, th = ROWS * CELL;
        g.fill(tx, gy, tx + 4, gy + th, 0xFF101010);
        if (ms > 0) {
            int h = Math.max(12, th * ROWS / ((view.size() + COLS - 1) / COLS));
            int y = gy + (th - h) * scroll / ms;
            g.fill(tx, y, tx + 4, y + h, 0xFF909090);
        }
        if (view.isEmpty()) g.drawString(font, Component.translatable("gui.zaiabench.empty"), gx + 4, gy + 4, 0xFFAAAAAA, false);

        int x0 = left + 168, y0 = top + 20;
        if (sel == null) {
            g.drawWordWrap(font, Component.translatable("gui.zaiabench.hint", radius), x0, y0, 144, 0xFFBBBBBB);
        } else {
            g.renderItem(sel.stack(), x0, y0 - 4);
            g.drawString(font, font.plainSubstrByWidth(sel.name(), 124), x0 + 20, y0, 0xFFFFFFFF, false);
        }
        super.render(g, mx, my, pt);
        if (sel != null) renderInfo(g, x0, top + 84);
        if (hover != null) g.renderTooltip(font, hover.stack(), mx, my);
    }

    private void renderInfo(GuiGraphics g, int x, int y) {
        if (detail == null || !sel.id().equals(detail.id())) return;
        if (detail.units() <= 0) { g.drawString(font, Component.translatable("gui.zaiabench.none"), x, y, 0xFFFF6060, false); return; }
        List<Component> lines = new ArrayList<>();
        lines.add(Component.translatable("gui.zaiabench.make", detail.units(), detail.max()).withStyle(s -> s.withColor(0xFFE0A0)));
        lines.add(Component.translatable("gui.zaiabench.steps").withStyle(s -> s.withColor(0x80C0FF)));
        for (Net.Cnt c : detail.steps()) lines.add(Component.literal("› " + nm(c.id()) + " ×" + c.n()));
        lines.add(Component.translatable("gui.zaiabench.uses").withStyle(s -> s.withColor(0x80FF80)));
        for (Net.Cnt c : detail.uses()) lines.add(Component.literal("• " + nm(c.id()) + " ×" + c.n()));
        if (!detail.extra().isEmpty()) {
            lines.add(Component.translatable("gui.zaiabench.extra").withStyle(s -> s.withColor(0xA0A0A0)));
            for (Net.Cnt c : detail.extra()) lines.add(Component.literal("+ " + nm(c.id()) + " ×" + c.n()));
        }
        int max = (top + H - 6 - y) / 9;
        for (int i = 0; i < lines.size() && i < max; i++) {
            Component l = i == max - 1 && lines.size() > max ? Component.literal("...") : lines.get(i);
            g.drawString(font, font.plainSubstrByWidth(l.getString(), 148), x, y + i * 9, 0xFFFFFFFF, false);
        }
    }
}

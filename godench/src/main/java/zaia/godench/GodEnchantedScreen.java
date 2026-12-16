package zaia.godench;

import net.minecraft.Util;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.util.Mth;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.Enchantment;
import net.minecraftforge.registries.ForgeRegistries;
import org.lwjgl.glfw.GLFW;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Custom altar GUI. One row per compatible enchantment with  -10 / - / [level] / + / +10 / MAX.  Nothing is applied until
 * APPLY is pressed; the preview slot shows the result. Numbers count up smoothly, the border and button pulse, and Apply
 * bursts sparks out of the preview slot.
 */
public class GodEnchantedScreen extends AbstractContainerScreen<GodEnchantedMenu> {
    private static final int W = 280, H = 268;
    private static final int LIST_X = 8, LIST_Y = 50, LIST_W = 264, LIST_H = 90, ROW_Y0 = 63, ROW_H = 18, VISIBLE = 4;
    // column offsets inside a row (relative to the panel's left edge)
    private static final int C_NAME = 6, C_CUR = 104, C_M10 = 124, C_M1 = 144, C_FIELD = 158, C_P1 = 194, C_P10 = 208, C_MAX = 228;

    private static final class Row {
        final Enchantment e; final String id; final String name; int cur, want; float shown;
        Row(Enchantment e, int cur) {
            this.e = e; this.cur = cur; this.want = cur; this.shown = cur;
            ResourceLocation rl = ForgeRegistries.ENCHANTMENTS.getKey(e);
            this.id = rl == null ? "" : rl.toString();
            this.name = Component.translatable(e.getDescriptionId()).getString();
        }
    }

    private static final class Spark { float x, y, vx, vy, life; }

    private final List<Row> rows = new ArrayList<>();
    private final List<Spark> sparks = new ArrayList<>();
    private final Random rnd = new Random();
    private ItemStack lastStack = ItemStack.EMPTY, ghost = ItemStack.EMPTY;
    private int scroll, selected = -1, editing = -1;
    private EditBox edit;
    private float flash;
    private long lastNanos = Util.getNanos();

    public GodEnchantedScreen(GodEnchantedMenu m, Inventory inv, Component title) {
        super(m, inv, title);
        imageWidth = W; imageHeight = H;
    }

    @Override
    protected void init() {
        super.init();
        edit = new EditBox(font, 0, 0, 30, 10, Component.empty());
        edit.setBordered(false);
        edit.setMaxLength(3);
        edit.setFilter(s -> s.matches("\\d{0,3}"));
        edit.setResponder(s -> {
            if (editing >= 0 && editing < rows.size() && !s.isEmpty()) rows.get(editing).want = Mth.clamp(Integer.parseInt(s), 0, menu.maxFor(rows.get(editing).e));
            refreshGhost();
        });
        addWidget(edit);
        rebuild(true);
    }

    // ---------------------------------------------------------------- state

    private void rebuild(boolean keepSelection) {
        ItemStack st = menu.item();
        String keep = keepSelection && selected >= 0 && selected < rows.size() ? rows.get(selected).id : null;
        rows.clear();
        editing = -1;
        if (edit != null) edit.setFocused(false);
        if (!st.isEmpty()) {
            Map<Enchantment, Integer> has = EnchantStore.get(st);
            List<Row> tmp = new ArrayList<>();
            for (Enchantment e : EnchantStore.compatible(st)) if (menu.offers(e, has.containsKey(e))) tmp.add(new Row(e, has.getOrDefault(e, 0)));
            tmp.sort(Comparator.<Row>comparingInt(r -> r.cur > 0 ? 0 : 1).thenComparing(r -> r.name));
            rows.addAll(tmp);
        }
        selected = -1;
        if (keep != null) for (int i = 0; i < rows.size(); i++) if (rows.get(i).id.equals(keep)) selected = i;
        scroll = Mth.clamp(scroll, 0, Math.max(0, rows.size() - VISIBLE));
        lastStack = st.copy();
        refreshGhost();
    }

    private void refreshGhost() {
        ItemStack st = menu.item();
        if (st.isEmpty()) { ghost = ItemStack.EMPTY; return; }
        Map<Enchantment, Integer> m = new LinkedHashMap<>(EnchantStore.get(st));
        for (Row r : rows) { if (r.want > 0) m.put(r.e, r.want); else m.remove(r.e); }
        ghost = EnchantStore.set(st, m);
    }

    private int costNow() {
        Map<Enchantment, Integer> cur = new LinkedHashMap<>(), want = new LinkedHashMap<>();
        for (Row r : rows) { if (r.cur > 0) cur.put(r.e, r.cur); if (r.want > 0) want.put(r.e, r.want); }
        return GodEnchantedMenu.cost(cur, want);
    }

    private int changes() { int n = 0; for (Row r : rows) if (r.want != r.cur) n++; return n; }

    @Override
    protected void containerTick() {
        super.containerTick();
        if (!ItemStack.isSameItemSameTags(lastStack, menu.item()) || lastStack.isEmpty() != menu.item().isEmpty()) rebuild(true);
        for (Row r : rows) r.shown += (r.want - r.shown) * 0.4f;
    }

    private void apply() {
        List<String> ids = new ArrayList<>(); List<Integer> lv = new ArrayList<>();
        for (Row r : rows) if (r.want != r.cur) { ids.add(r.id); lv.add(r.want); }
        if (ids.isEmpty()) return;
        Net.CH.sendToServer(new Net.Apply(ids.toArray(new String[0]), lv.stream().mapToInt(Integer::intValue).toArray()));
        flash = 1f;
        float cx = leftPos + 69, cy = topPos + 37;
        for (int i = 0; i < 40; i++) {
            Spark s = new Spark(); s.x = cx; s.y = cy;
            double a = rnd.nextDouble() * Math.PI * 2, sp = 20 + rnd.nextDouble() * 70;
            s.vx = (float) (Math.cos(a) * sp); s.vy = (float) (Math.sin(a) * sp) - 20; s.life = 0.6f + rnd.nextFloat() * 0.5f;
            sparks.add(s);
        }
    }

    private void change(Row r, int delta) {
        int top = menu.maxFor(r.e);
        r.want = Mth.clamp(r.want + delta, 0, Math.max(top, r.cur));
        if (editing >= 0 && rows.get(editing) == r) edit.setValue(String.valueOf(r.want));
        refreshGhost();
    }

    // ---------------------------------------------------------------- input

    private boolean in(double mx, double my, int x, int y, int w, int h) { return mx >= leftPos + x && mx < leftPos + x + w && my >= topPos + y && my < topPos + y + h; }

    private int rowAt(double my, double mx) {
        if (mx < leftPos + LIST_X || mx >= leftPos + LIST_X + LIST_W - 8) return -1;
        int i = (int) ((my - topPos - ROW_Y0) / ROW_H);
        if (my < topPos + ROW_Y0 || i < 0 || i >= VISIBLE) return -1;
        i += scroll;
        return i < rows.size() ? i : -1;
    }

    @Override
    public boolean mouseClicked(double mx, double my, int btn) {
        if (btn == 0) {
            if (in(mx, my, 200, 146, 72, 20)) { apply(); return true; }
            if (in(mx, my, 200, 168, 72, 14)) { for (Row r : rows) r.want = r.cur; editing = -1; edit.setFocused(false); refreshGhost(); return true; }
            int i = rowAt(my, mx);
            if (i >= 0) {
                Row r = rows.get(i);
                selected = i;
                int mult = hasShiftDown() ? 10 : hasControlDown() ? 25 : 1;
                int rx = LIST_X + 0;
                if (in(mx, my, rx + C_M10, ROW_Y0 + (i - scroll) * ROW_H, 18, 16)) { change(r, -10 * mult); return true; }
                if (in(mx, my, rx + C_M1, ROW_Y0 + (i - scroll) * ROW_H, 12, 16)) { change(r, -1 * mult); return true; }
                if (in(mx, my, rx + C_P1, ROW_Y0 + (i - scroll) * ROW_H, 12, 16)) { change(r, 1 * mult); return true; }
                if (in(mx, my, rx + C_P10, ROW_Y0 + (i - scroll) * ROW_H, 18, 16)) { change(r, 10 * mult); return true; }
                if (in(mx, my, rx + C_MAX, ROW_Y0 + (i - scroll) * ROW_H, 26, 16)) { change(r, r.want >= menu.maxFor(r.e) ? -r.want : menu.maxFor(r.e) - r.want); return true; }
                if (in(mx, my, rx + C_FIELD, ROW_Y0 + (i - scroll) * ROW_H, 34, 16)) {
                    editing = i; edit.setValue(String.valueOf(r.want)); edit.setFocused(true); setFocused(edit); return true;
                }
                return true;
            }
            if (editing >= 0) { editing = -1; edit.setFocused(false); }
        }
        return super.mouseClicked(mx, my, btn);
    }

    @Override
    public boolean mouseScrolled(double mx, double my, double d) {
        if (in(mx, my, LIST_X, LIST_Y, LIST_W, LIST_H)) {
            scroll = Mth.clamp(scroll - (int) Math.signum(d), 0, Math.max(0, rows.size() - VISIBLE));
            return true;
        }
        return super.mouseScrolled(mx, my, d);
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        if (editing >= 0) {
            if (key == GLOW_ESC) { editing = -1; edit.setFocused(false); return true; }
            if (key == GLFW.GLFW_KEY_ENTER || key == GLFW.GLFW_KEY_KP_ENTER) {
                if (editing < rows.size() && !edit.getValue().isEmpty()) rows.get(editing).want = Mth.clamp(Integer.parseInt(edit.getValue()), 0, menu.maxFor(rows.get(editing).e));
                editing = -1; edit.setFocused(false); refreshGhost(); return true;
            }
            edit.keyPressed(key, scan, mods);
            return true;       // never let a typed letter reach the "close inventory" key
        }
        return super.keyPressed(key, scan, mods);
    }

    private static final int GLOW_ESC = GLFW.GLFW_KEY_ESCAPE;

    @Override
    public boolean charTyped(char c, int mods) {
        if (editing >= 0) return edit.charTyped(c, mods);
        return super.charTyped(c, mods);
    }

    // ---------------------------------------------------------------- drawing

    private static void bevel(GuiGraphics g, int x, int y, int w, int h, int fill, int hi, int lo) {
        g.fill(x, y, x + w, y + h, fill);
        g.fill(x, y, x + w, y + 1, hi); g.fill(x, y, x + 1, y + h, hi);
        g.fill(x, y + h - 1, x + w, y + h, lo); g.fill(x + w - 1, y, x + w, y + h, lo);
    }

    private static int mix(int a, int b, float t) {
        int r = (int) (((a >> 16) & 255) * (1 - t) + ((b >> 16) & 255) * t), gg = (int) (((a >> 8) & 255) * (1 - t) + ((b >> 8) & 255) * t), bl = (int) ((a & 255) * (1 - t) + (b & 255) * t);
        return 0xFF000000 | r << 16 | gg << 8 | bl;
    }

    @Override
    protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        float time = (Util.getMillis() % 100000L) / 1000f;
        float pulse = 0.5f + 0.5f * Mth.sin(time * 2.2f);
        int x = leftPos, y = topPos;
        // glowing border
        for (int i = 6; i >= 1; i--) g.renderOutline(x - i, y - i, W + 2 * i, H + 2 * i, ((int) ((14 + 26 * pulse) / i * 2) << 24) | 0x9A4BFF);
        bevel(g, x, y, W, H, 0xFFC6C6C6, 0xFFFFFFFF, 0xFF555555);
        g.renderOutline(x - 1, y - 1, W + 2, H + 2, 0xFF1A1226);
        g.drawString(font, Component.translatable(menu.poor ? "gui.godench.title.poor" : "gui.godench.title"), x + 10, y + 8, 0xFF202028, false);

        // slots
        for (Slot s : menu.slots) bevel(g, x + s.x - 1, y + s.y - 1, 18, 18, 0xFF8B8B8B, 0xFF373737, 0xFFFFFFFF);
        bevel(g, x + 60, y + 27, 18, 18, 0xFF8B8B8B, 0xFF373737, 0xFFFFFFFF);          // preview slot frame
        int glowCol = ((int) (90 + 120 * pulse) << 24) | 0xB070FF;
        if (!ghost.isEmpty()) g.renderOutline(x + 59, y + 26, 20, 20, glowCol);
        // arrow
        g.fill(x + 38, y + 35, x + 52, y + 38, 0xFF6A6A6A);
        for (int i = 0; i < 4; i++) g.fill(x + 52 + i, y + 33 + i, x + 53 + i, y + 40 - i, 0xFF6A6A6A);

        ItemStack st = menu.item();
        if (st.isEmpty()) {
            g.drawString(font, Component.translatable("gui.godench.none"), x + 86, y + 32, 0xFF5A4A78, false);
        } else {
            g.drawString(font, font.plainSubstrByWidth(st.getHoverName().getString(), 180), x + 86, y + 26, 0xFF202028, false);
            int n = changes();
            g.drawString(font, n == 0 ? Component.translatable("gui.godench.unchanged") : Component.translatable(menu.poor ? "gui.godench.pending.poor" : "gui.godench.pending", n, costNow()), x + 86, y + 38,
                    n == 0 ? 0xFF707080 : 0xFF6A2BC0, false);
        }

        // list panel
        bevel(g, x + LIST_X, y + LIST_Y, LIST_W, LIST_H, 0xFF20182C, 0xFF0A0610, 0xFF7A66A0);
        g.drawString(font, Component.translatable("gui.godench.scroll"), x + LIST_X + 6, y + LIST_Y + 4, 0xFF9680C0, false);
        if (rows.isEmpty() && !st.isEmpty()) g.drawString(font, Component.translatable("gui.godench.nocompat"), x + LIST_X + 6, y + ROW_Y0 + 4, 0xFFB090E0, false);
        g.enableScissor(x + LIST_X + 2, y + ROW_Y0 - 1, x + LIST_X + LIST_W - 2, y + ROW_Y0 + VISIBLE * ROW_H);
        for (int v = 0; v < VISIBLE && v + scroll < rows.size(); v++) drawRow(g, rows.get(v + scroll), v + scroll, v, mx, my, pulse);
        g.disableScissor();
        // scrollbar
        if (rows.size() > VISIBLE) {
            int th = LIST_H - 20, hh = Math.max(8, th * VISIBLE / rows.size()), ty = y + ROW_Y0 + (th - hh) * scroll / (rows.size() - VISIBLE);
            g.fill(x + LIST_X + LIST_W - 7, y + ROW_Y0, x + LIST_X + LIST_W - 3, y + ROW_Y0 + th, 0xFF0A0610);
            g.fill(x + LIST_X + LIST_W - 7, ty, x + LIST_X + LIST_W - 3, ty + hh, 0xFF9A6BE0);
        }

        // info panel
        bevel(g, x + 8, y + 144, 184, 24, 0xFF1C1228, 0xFF0A0610, 0xFF6E46AA);
        String p = menu.poor ? ".poor" : "";
        String[] l = {Component.translatable("gui.godench.line1" + p, GodConfig.POOR_XP_PER_LEVEL.get()).getString(), Component.translatable("gui.godench.line2" + p).getString(),
                Component.translatable("gui.godench.line3" + p, EnchantStore.HARD_MAX).getString(), Component.translatable("gui.godench.line4" + p).getString()};
        for (int i = 0; i < 4; i++) {
            int lx = x + 13 + (i % 2) * 78 + (i % 2 == 1 ? 8 : 0), ly = y + 148 + (i / 2) * 9;
            g.drawString(font, "✔", lx, ly, 0xFFB98CFF, false);
            g.drawString(font, font.plainSubstrByWidth(l[i], 72), lx + 9, ly, 0xFFD9C4FF, false);
        }
        g.drawString(font, Component.translatable("gui.godench.hint"), x + 8, y + 173, 0xFF5A4A78, false);

        // buttons
        boolean can = changes() > 0;
        boolean hov = in(mx, my, 200, 146, 72, 20);
        int bc = !can ? 0xFF6E6382 : mix(0xFF8F3FEF, 0xFFB46BFF, hov ? 1f : pulse * 0.6f);
        if (can) for (int i = 4; i >= 1; i--) g.renderOutline(x + 200 - i, y + 146 - i, 72 + 2 * i, 20 + 2 * i, ((int) ((20 + 40 * pulse) / i) << 24) | 0xB070FF);
        bevel(g, x + 200, y + 146, 72, 20, bc, can ? 0xFFE0C0FF : 0xFF9A90AA, 0xFF3A1070);
        g.drawCenteredString(font, Component.translatable("gui.godench.apply"), x + 236, y + 152, can ? 0xFFFFFFFF : 0xFFC0B8CC);
        bevel(g, x + 200, y + 168, 72, 14, in(mx, my, 200, 168, 72, 14) ? 0xFF7A6A96 : 0xFF625478, 0xFFA898C0, 0xFF2A2038);
        g.drawCenteredString(font, Component.translatable("gui.godench.reset"), x + 236, y + 171, 0xFFFFFFFF);
    }

    private void drawRow(GuiGraphics g, Row r, int index, int vis, int mx, int my, float pulse) {
        int x = leftPos + LIST_X, y = topPos + ROW_Y0 + vis * ROW_H;
        boolean sel = index == selected, changed = r.want != r.cur;
        int bg = sel ? mix(0xFF462A6E, 0xFF5E3892, pulse) : changed ? 0xFF2E2244 : 0xFF2A2036;
        g.fill(x + 2, y, x + LIST_W - 10, y + 17, bg);
        if (sel) g.renderOutline(x + 2, y, LIST_W - 12, 17, 0xFFC08CFF);
        boolean curse = r.e.isCurse();
        g.drawString(font, font.plainSubstrByWidth(r.name, 92), x + C_NAME, y + 5, curse ? 0xFFFF7A7A : sel ? 0xFFFFFFFF : 0xFFD8CCE8, false);
        g.drawString(font, String.valueOf(r.cur), x + C_CUR - font.width(String.valueOf(r.cur)) / 2 + 4, y + 5, 0xFF9A9AAA, false);
        g.drawString(font, ">", x + 116, y + 5, 0xFFA070E0, false);
        button(g, x + C_M10, y, 18, "-10", mx, my);
        button(g, x + C_M1, y, 12, "-", mx, my);
        button(g, x + C_P1, y, 12, "+", mx, my);
        button(g, x + C_P10, y, 18, "+10", mx, my);
        button(g, x + C_MAX, y, 26, Component.translatable("gui.godench.max").getString(), mx, my);
        // value field
        g.fill(x + C_FIELD, y + 1, x + C_FIELD + 34, y + 16, 0xFF0A0610);
        g.renderOutline(x + C_FIELD, y + 1, 34, 15, editing == index ? 0xFFC08CFF : 0xFF5A4680);
        if (editing == index) {
            edit.setX(x + C_FIELD + 3); edit.setY(y + 4); edit.setWidth(30);
            edit.render(g, mx, my, 0);
        } else {
            String v = String.valueOf(Math.round(r.shown));
            g.drawCenteredString(font, v, x + C_FIELD + 17, y + 5, changed ? 0xFF9CFF9C : 0xFF8A8A98);
        }
    }

    private void button(GuiGraphics g, int x, int y, int w, String label, int mx, int my) {
        boolean hov = mx >= x && mx < x + w && my >= y + 1 && my < y + 16;
        bevel(g, x, y + 1, w, 15, hov ? 0xFF8A62C0 : 0xFF624690, 0xFFB898E0, 0xFF2E1A50);
        g.drawCenteredString(font, label, x + w / 2, y + 5, 0xFFFFFFFF);
    }

    @Override protected void renderLabels(GuiGraphics g, int mx, int my) { }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        long now = Util.getNanos();
        float dt = Math.min(0.1f, (now - lastNanos) / 1e9f);
        lastNanos = now;
        renderBackground(g);
        super.render(g, mx, my, pt);
        // preview item (rendered over the preview slot frame)
        if (!ghost.isEmpty()) {
            g.renderItem(ghost, leftPos + 61, topPos + 28);
            g.renderItemDecorations(font, ghost, leftPos + 61, topPos + 28);
        }
        // sparks and flash
        if (flash > 0) {
            float k = 1f - flash;
            int a = (int) (200 * flash);
            g.renderOutline(leftPos + 69 - (int) (k * 40), topPos + 37 - (int) (k * 40), (int) (k * 80), (int) (k * 80), (a << 24) | 0xE0B0FF);
            g.fill(leftPos + 58, topPos + 25, leftPos + 80, topPos + 47, ((int) (140 * flash) << 24) | 0xFFFFFF);
            flash = Math.max(0, flash - dt * 2.2f);
        }
        for (int i = sparks.size() - 1; i >= 0; i--) {
            Spark s = sparks.get(i);
            s.life -= dt; s.x += s.vx * dt; s.y += s.vy * dt; s.vy += 60 * dt;
            if (s.life <= 0) { sparks.remove(i); continue; }
            int a = (int) (255 * Mth.clamp(s.life * 1.6f, 0, 1));
            g.fill((int) s.x, (int) s.y, (int) s.x + 2, (int) s.y + 2, (a << 24) | 0xD9A8FF);
        }
        if (!ghost.isEmpty() && in(mx, my, 60, 27, 18, 18)) g.renderTooltip(font, ghost, mx, my);
        else renderTooltip(g, mx, my);
    }
}

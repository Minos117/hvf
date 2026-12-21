package zaia.pipboy;

import com.mojang.math.Axis;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.game.ServerboundSetCarriedItemPacket;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ClickType;
import net.minecraft.world.item.ArmorItem;
import net.minecraft.world.item.ItemStack;

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

/** Fallout 4 style inventory list: categories, weights, a turning preview and per-item stats. */
public class PipInventoryScreen extends Screen {
    /** one list row; identical stackable stacks in the backpack are merged: total = all counts, wg = all weight, eq = any of them is in hand/worn */
    private record Ent(int inv, ItemStack st, int total, double wg, boolean eq) { }

    private final Player player;
    private final List<Ent> list = new ArrayList<>();
    private int cat, sel, scroll, ticks, px, py, pw, ph, lw, rows;
    private int[] catX = new int[Cat.values().length];

    public PipInventoryScreen() {
        super(Component.literal("Inventory"));
        player = Minecraft.getInstance().player;
    }

    @Override public boolean isPauseScreen() { return PipConfig.PAUSE.get() && ClientEvents.solo(); }

    @Override
    protected void init() {
        pw = Math.min(width - 12, 390); ph = Math.min(height - 12, 250);
        px = (width - pw) / 2; py = (height - ph) / 2;
        lw = (int) (pw * 0.56);
        rows = Math.max(3, (ph - 40 - 38) / Ui.ROW);
        rebuild();
    }

    private static ItemStack get(Inventory inv, int i) {
        return i < 36 ? inv.items.get(i) : i < 40 ? inv.armor.get(i - 36) : inv.offhand.get(0);
    }

    private boolean equipped(int i) { return i >= 36 || i == player.getInventory().selected; }

    private static int menuSlot(int i) { return i < 9 ? 36 + i : i < 36 ? i : i < 40 ? 8 - (i - 36) : 45; }

    private void rebuild() {
        Inventory inv = player.getInventory();
        Ent keep = sel < list.size() ? list.get(sel) : null;
        list.clear();
        for (int i = 0; i <= 40; i++) {
            ItemStack s = get(inv, i);
            if (s.isEmpty() || !Cat.values()[cat].match(s)) continue;
            Ent n = new Ent(i, s, s.getCount(), Weights.of(s), equipped(i));
            if (i < 36 && s.getMaxStackSize() > 1 && !s.isDamageableItem() && !Lock.is(i, s)) {
                int at = -1;
                for (int k = 0; k < list.size(); k++) { Ent o = list.get(k); if (o.inv < 36 && ItemStack.isSameItemSameTags(o.st, s) && !Lock.is(o.inv, o.st)) { at = k; break; } }
                if (at >= 0) {
                    Ent o = list.get(at);
                    boolean first = n.eq && !o.eq;
                    list.set(at, new Ent(first ? n.inv : o.inv, first ? n.st : o.st, o.total + n.total, o.wg + n.wg, o.eq || n.eq));
                    continue;
                }
            }
            list.add(n);
        }
        list.sort(Comparator.<Ent, String>comparing(e -> e.st.getHoverName().getString()).thenComparing(e -> e.inv));
        if (keep != null) {
            int at = -1;
            for (int i = 0; i < list.size(); i++) if (list.get(i).inv == keep.inv && ItemStack.isSameItemSameTags(list.get(i).st, keep.st)) { at = i; break; }
            if (at < 0) for (int i = 0; i < list.size(); i++) if (ItemStack.isSameItemSameTags(list.get(i).st, keep.st)) { at = i; break; }
            if (at >= 0) sel = at;
        }
        sel = Math.max(0, Math.min(sel, Math.max(0, list.size() - 1)));
        fixScroll();
    }

    private void fixScroll() {
        if (sel < scroll) scroll = sel;
        if (sel >= scroll + rows) scroll = sel - rows + 1;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, list.size() - rows)));
    }

    @Override
    public void tick() { if (++ticks % 4 == 0) rebuild(); }

    private void click(int slot, int button, ClickType t) {
        Minecraft.getInstance().gameMode.handleInventoryMouseClick(0, slot, button, t, player);
    }

    private void equip() {
        if (list.isEmpty()) return;
        Ent e = list.get(sel);
        int i = e.inv;
        if (i >= 36 || e.st.getItem() instanceof ArmorItem) click(menuSlot(i), 0, ClickType.QUICK_MOVE);
        else if (i < 9) {
            player.getInventory().selected = i;
            Minecraft.getInstance().getConnection().send(new ServerboundSetCarriedItemPacket(i));
        } else click(menuSlot(i), player.getInventory().selected, ClickType.SWAP);
        ticks = 3;
    }

    private void drop() {
        if (list.isEmpty()) return;
        if (Lock.is(list.get(sel).inv, list.get(sel).st)) { ClientEvents.lockBlocked(); return; }
        click(menuSlot(list.get(sel).inv), hasShiftDown() ? 1 : 0, ClickType.THROW);
        ticks = 3;
    }

    private void move(int d) {
        if (list.isEmpty()) return;
        sel = Math.floorMod(sel + d, list.size());
        fixScroll();
    }

    private void setCat(int d) {
        cat = Math.floorMod(cat + d, Cat.values().length);
        sel = 0; scroll = 0;
        rebuild();
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        ClientEvents.swallow();
        var mc = Minecraft.getInstance();
        if (mc.options.keyInventory.matches(key, scan)) { onClose(); return true; }
        switch (key) {
            case 265, 87 -> move(-1);
            case 264, 83 -> move(1);
            case 263, 65 -> setCat(-1);
            case 262, 68 -> setCat(1);
            case 257, 335, 32 -> equip();
            case 88 -> drop();
            case 70 -> { if (!list.isEmpty()) mc.setScreen(new FavScreen(list.get(sel).st, this)); }
            case 76 -> { if (!list.isEmpty()) Lock.toggle(list.get(sel).inv, list.get(sel).st); }
            case 258 -> onClose();
            case 86 -> zaia.bench.Net.CH.sendToServer(new zaia.bench.Net.StashOpen());
            case 67 -> mc.setScreen(new PipStatScreen());
            default -> { return super.keyPressed(key, scan, mods); }
        }
        return true;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double d) { move(d > 0 ? -1 : 1); return true; }

    @Override
    public boolean mouseClicked(double mx, double my, int button) {
        var mc = Minecraft.getInstance();
        int ty = py + 6;
        if (my >= ty - 2 && my < ty + 10) {
            int tx = px + 8;
            int w1 = font.width("STAT") + 10;
            if (mx >= tx && mx < tx + w1) { mc.setScreen(new PipStatScreen()); return true; }
            int mxx = tx + w1 + 8 + font.width("INV") + 10 + 8;
            if (mx >= mxx && mx < mxx + font.width("MAP") + 10) { mc.setScreen(new PipMapScreen()); return true; }
            int cxx = mxx + font.width("MAP") + 18;
            if (mx >= cxx && mx < cxx + font.width("CRAFT") + 10) { zaia.bench.Bench.openPip(); return true; }
            int sw = font.width("[RECIPES]") + 10;
            if (mx >= px + pw - sw - 4 && mx < px + pw - 4) { mc.setScreen(new RecipeScreen()); return true; }
        }
        int cy = py + 24;
        if (my >= cy - 2 && my < cy + 10) {
            for (int i = 0; i < catX.length; i++) {
                int w = font.width(Cat.values()[i].name()) + 6;
                if (mx >= catX[i] && mx < catX[i] + w) { cat = i; sel = 0; scroll = 0; rebuild(); return true; }
            }
        }
        int ly = py + 40, lx = px + 8;
        if (mx >= lx && mx < lx + lw && my >= ly && my < ly + rows * Ui.ROW) {
            int idx = scroll + (int) ((my - ly) / Ui.ROW);
            if (idx < list.size()) {
                if (idx == sel && button == 0) equip();
                else sel = idx;
                if (button == 1) { sel = idx; drop(); }
                return true;
            }
        }
        return super.mouseClicked(mx, my, button);
    }

    @Override
    public void render(GuiGraphics g, int mx, int my, float pt) {
        boolean a = Ui.begin(g, px, py, pw, ph);
        renderInner(g, mx, my, pt);
        Ui.end(g, a, px, py, pw, ph);
    }

    private void renderInner(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        Ui.panel(g, px, py, pw, ph);
        int ty = py + 6, tx = px + 8;
        tx += Ui.tab(g, font, "STAT", tx, ty, false) + 8;
        tx += Ui.tab(g, font, "INV", tx, ty, true) + 8;
        tx += Ui.tab(g, font, "MAP", tx, ty, false) + 8;
        Ui.tab(g, font, "CRAFT", tx, ty, false);
        String sv = "[RECIPES]";
        g.drawString(font, sv, px + pw - font.width(sv) - 8, ty, Ui.DIM, false);
        Ui.line(g, px + 4, py + 18, px + pw - 4);

        int cx = px + 8, cy = py + 24;
        for (int i = 0; i < catX.length; i++) {
            catX[i] = cx;
            String n = Cat.values()[i].name();
            int w = font.width(n) + 6;
            g.drawString(font, n, cx + 3, cy, i == cat ? Ui.G : Ui.DIM, false);
            if (i == cat) g.fill(cx, cy + 10, cx + w, cy + 11, Ui.G);
            cx += w + 6;
        }

        int ly = py + 40, lx = px + 8;
        for (int r = 0; r < rows; r++) {
            int idx = scroll + r;
            if (idx >= list.size()) break;
            Ent e = list.get(idx);
            String name = (e.eq ? "[E] " : "") + e.st.getHoverName().getString() + (e.total > 1 ? " (" + e.total + ")" : "");
            Ui.row(g, font, lx, ly + r * Ui.ROW, lw, name, Ui.num(e.wg), idx == sel, false, e.st);
            int sx = lx + lw - 6 - font.width(Ui.num(e.wg)) - 8;
            if (Fav.is(e.st)) Ui.star(g, sx, ly + r * Ui.ROW + 1, idx == sel ? 0xFF050D06 : 0xFFFFD84A);
            if (Lock.is(e.inv, e.st)) Ui.lock(g, sx - (Fav.is(e.st) ? 8 : 0), ly + r * Ui.ROW + 1, idx == sel ? 0xFF050D06 : 0xFFFF6A4A);
        }
        if (list.isEmpty()) g.drawString(font, "(empty)", lx + 3, ly, Ui.DIM, false);
        if (list.size() > rows) {
            int bh = rows * Ui.ROW, th = Math.max(8, bh * rows / list.size());
            int bt = ly + (bh - th) * scroll / Math.max(1, list.size() - rows);
            g.fill(lx + lw + 1, ly, lx + lw + 2, ly + bh, Ui.LINE);
            g.fill(lx + lw, bt, lx + lw + 3, bt + th, Ui.G);
        }

        int rx = lx + lw + 10, rw = px + pw - 8 - rx;
        if (!list.isEmpty()) detail(g, list.get(sel).st, list.get(sel).total, list.get(sel).wg, rx, ly, rw);

        int fy = py + ph - 15;
        Ui.line(g, px + 4, fy - 14, px + pw - 4);
        double cur = Weights.carried(player.getInventory()), max = Ui.maxWeight();
        g.drawString(font, Ui.weight(cur, max), px + 8, fy - 10, cur > max ? Ui.RED : Ui.G, false);
        String hp = "HP " + (int) Math.ceil(player.getHealth()) + " / " + (int) player.getMaxHealth();
        g.drawString(font, hp + "   LV " + player.experienceLevel, px + pw - font.width(hp + "   LV " + player.experienceLevel) - 8, fy - 10, Ui.G, false);
        String hint = "Enter equip  X drop  F favorite  L lock  V stash  C next page  Tab close";
        g.drawString(font, hint, px + 8, fy + 1, Ui.DIM, false);

        super.render(g, mx, my, pt);
        int rowIdx = scroll + (my - ly) / Ui.ROW;
        if (mx >= lx && mx < lx + lw && my >= ly && my < ly + rows * Ui.ROW && rowIdx >= 0 && rowIdx < list.size()) g.renderTooltip(font, list.get(rowIdx).st, mx, my);
    }

    private double attr(ItemStack s, EquipmentSlot slot, Attribute a) {
        double v = 0;
        for (AttributeModifier m : s.getAttributeModifiers(slot).get(a)) v += m.getAmount();
        return v;
    }

    private void detail(GuiGraphics g, ItemStack s, int total, double wg, int x, int y, int w) {
        int bh = Math.min(72, ph / 3);
        g.renderOutline(x, y, w, bh, Ui.LINE);
        g.pose().pushPose();
        g.pose().translate(x + w / 2f, y + bh / 2f, 0);
        float sc = Math.min(w, bh) / 16f * 0.8f;
        g.pose().scale(sc, sc, sc);
        g.pose().translate(0, 0, -100);        // renderItem adds its own +150 in z: cancel most of it so the turn pivots on the box centre
        g.renderItem(s, -8, -8);
        g.pose().popPose();

        int yy = y + bh + 6;
        g.drawString(font, font.plainSubstrByWidth(s.getHoverName().getString(), w), x, yy, Ui.G, false);
        yy += 13;
        List<String[]> st = new ArrayList<>();
        EquipmentSlot es = s.getItem() instanceof ArmorItem a ? a.getEquipmentSlot() : EquipmentSlot.MAINHAND;
        double dmg = attr(s, EquipmentSlot.MAINHAND, Attributes.ATTACK_DAMAGE);
        if (dmg > 0) st.add(new String[]{"DMG", Ui.num(dmg + 1)});
        double arm = attr(s, es, Attributes.ARMOR);
        if (arm > 0) st.add(new String[]{"ARMOR", Ui.num(arm)});
        st.addAll(GunInfo.rows(s));
        var fp = s.getFoodProperties(player);
        if (fp != null) st.add(new String[]{"FOOD", "+" + fp.getNutrition()});
        if (s.isDamageableItem()) st.add(new String[]{"DUR", (s.getMaxDamage() - s.getDamageValue()) + " / " + s.getMaxDamage()});
        st.add(new String[]{"WG", Ui.num(Weights.unit(s))});
        if (total > 1) st.add(new String[]{"TOTAL WG", Ui.num(wg)});
        for (String[] r : st) {
            if (yy > py + ph - 36) break;
            Ui.line(g, x, yy - 2, x + w);
            g.drawString(font, r[0], x + 2, yy, Ui.DIM, false);
            g.drawString(font, r[1], x + w - font.width(r[1]) - 2, yy, Ui.G, false);
            yy += 12;
        }
    }
}

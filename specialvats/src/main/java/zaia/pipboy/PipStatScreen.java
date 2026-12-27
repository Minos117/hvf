package zaia.pipboy;

import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.network.chat.Component;
import net.minecraft.util.FormattedCharSequence;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffectUtil;
import net.minecraft.world.entity.player.Player;

import java.util.ArrayList;
import java.util.List;

/** STAT page: status numbers, the SPECIAL values of the SpecialVats mod (when installed) and active effects. */
public class PipStatScreen extends Screen {
    private static final String[] SUB = {"STATUS", "SPECIAL", "PERKS", "EFFECTS"};
    private static final String[] STATS = {"strength", "perception", "endurance", "charisma", "intelligence", "agility", "luck"};
    private final Player player;
    private int sub, sel, px, py, pw, ph, lw, scroll, limbBase;
    private final int[] subX = new int[SUB.length];

    public PipStatScreen() {
        super(Component.literal("Stat"));
        player = Minecraft.getInstance().player;
    }

    @Override public boolean isPauseScreen() { return PipConfig.PAUSE.get() && ClientEvents.solo(); }

    @Override
    protected void init() {
        pw = Math.min(width - 12, 390); ph = Math.min(height - 12, 250);
        px = (width - pw) / 2; py = (height - ph) / 2;
        lw = (int) (pw * 0.5);
    }

    private static Object data() {
        try { return Class.forName("zaia.vats.ClientHooks").getField("data").get(null); } catch (Throwable t) { return null; }
    }

    /** from the optional zaiasurvival mod: {body C, ambient C, thirst %} or null when it is not installed / nothing received yet */
    private static float[] survival() {
        try {
            Class<?> c = Class.forName("zaia.survival.ClientBody");
            if (!c.getField("seen").getBoolean(null)) return null;
            return new float[]{c.getField("temp").getFloat(null), c.getField("ambient").getFloat(null), c.getField("thirst").getFloat(null)};
        } catch (Throwable t) { return null; }
    }

    private static String illness() {
        try { return (String) Class.forName("zaia.survival.ClientBody").getField("ill").get(null); } catch (Throwable t) { return null; }
    }

    private static int[] vals(Object d) {
        try { return (int[]) d.getClass().getField("v").get(d); } catch (Throwable t) { return null; }
    }

    private static int num(Object d, String f) {
        try { return d.getClass().getField(f).getInt(d); } catch (Throwable t) { return 0; }
    }

    private static float call(Object d, String m) {
        try { return ((Number) d.getClass().getMethod(m).invoke(d)).floatValue(); } catch (Throwable t) { return 0; }
    }

    @Override
    public boolean keyPressed(int key, int scan, int mods) {
        ClientEvents.swallow();
        var mc = Minecraft.getInstance();
        if (mc.options.keyInventory.matches(key, scan)) { onClose(); return true; }
        switch (key) {
            case 265, 87 -> sel = Math.max(0, sel - 1);
            case 264, 83 -> sel++;
            case 263, 65 -> { sub = Math.floorMod(sub - 1, SUB.length); sel = 0; }
            case 262, 68 -> { sub = Math.floorMod(sub + 1, SUB.length); sel = 0; }
            case 257, 335 -> act();
            case 258 -> onClose();
            case 67 -> mc.setScreen(new PipMapScreen());
            default -> { return super.keyPressed(key, scan, mods); }
        }
        return true;
    }

    private void act() {
        if (sub == 0 && sel >= limbBase && sel < limbBase + Limb.N) Net.CH.sendToServer(new Net.Treat(sel - limbBase));
        else if (sub == 1 && !zaia.vats.ClientHooks.data.locked) Minecraft.getInstance().setScreen(new zaia.vats.SpecialScreen());
        else if (sub == 2 && perkWhy(sel) == null) zaia.vats.Net.CH.sendToServer(new zaia.vats.Net.Buy(sel));
    }

    private static String perkWhy(int i) {
        var p = zaia.vats.Perk.values()[i];
        var d = zaia.vats.ClientHooks.data;
        int r = d.rank(p);
        if (!d.locked) return "specialvats.why.locked";
        if (r >= zaia.vats.Perk.MAX_RANK) return "specialvats.why.max";
        if (p.special != null && d.eff(p.special) >= zaia.vats.SpecialData.MAX) return "specialvats.why.stat10";
        if (d.level < zaia.vats.Perk.reqLevel(r + 1)) return "specialvats.why.level";
        if (d.points <= 0) return "specialvats.why.points";
        return null;
    }

    @Override
    public boolean mouseScrolled(double x, double y, double d) { sel = Math.max(0, sel + (d > 0 ? -1 : 1)); return true; }

    @Override
    public boolean mouseClicked(double mx, double my, int b) {
        int ty = py + 6;
        if (my >= ty - 2 && my < ty + 10) {
            int tx = px + 8 + font.width("STAT") + 18;
            if (mx >= tx && mx < tx + font.width("INV") + 10) { Minecraft.getInstance().setScreen(new PipInventoryScreen()); return true; }
            int mxx = tx + font.width("INV") + 18;
            if (mx >= mxx && mx < mxx + font.width("MAP") + 10) { Minecraft.getInstance().setScreen(new PipMapScreen()); return true; }
            int cxx = mxx + font.width("MAP") + 18;
            if (mx >= cxx && mx < cxx + font.width("CRAFT") + 10) { zaia.bench.Bench.openPip(); return true; }
        }
        int cy = py + 24;
        if (my >= cy - 2 && my < cy + 10) for (int i = 0; i < SUB.length; i++)
            if (mx >= subX[i] && mx < subX[i] + font.width(SUB[i]) + 6) { sub = i; sel = 0; return true; }
        int ly = py + 40;
        if (mx >= px + 8 && mx < px + 8 + lw && my >= ly) { int n = scroll + (int) ((my - ly) / Ui.ROW); if (n == sel) act(); sel = n; return true; }
        return super.mouseClicked(mx, my, b);
    }

    private List<String[]> rows() {
        List<String[]> r = new ArrayList<>();
        Object d = data();
        if (sub == 0) {
            r.add(new String[]{"Health", (int) Math.ceil(player.getHealth()) + " / " + (int) player.getMaxHealth()});
            r.add(new String[]{"Food", player.getFoodData().getFoodLevel() + " / 20"});
            r.add(new String[]{"Armor", String.valueOf(player.getArmorValue())});
            r.add(new String[]{"Carry weight", Ui.weight(Weights.carried(player.getInventory()), Ui.maxWeight()).substring(7)});
            if (d != null) r.add(new String[]{"Radiation", num(d, "rad") + " / 1000"});
            float[] sv = survival();
            if (sv != null) {
                r.add(new String[]{"Body temp", String.format("%.1f C", sv[0]) + (sv[0] < 35f ? "  COLD" : sv[0] > 38.5f ? "  HOT" : "")});
                r.add(new String[]{"Ambient", Math.round(sv[1]) + " C"});
                r.add(new String[]{"Thirst", Math.round(sv[2]) + " %" + (sv[2] < 20f ? "  LOW" : "")});
                String ill = illness();
                r.add(new String[]{"Illness", ill == null || ill.isEmpty() ? "None" : ill});
            }
            if (d != null) {
                r.add(new String[]{"Level", String.valueOf(num(d, "level"))});
                r.add(new String[]{"XP", num(d, "xp") + " / " + (int) call(d, "xpNeed")});
                r.add(new String[]{"Action points", (int) call(d, "maxAp") + " max"});
            }
            limbBase = r.size();
            float[] c = Net.limbs;
            for (int i = 0; i < Limb.N; i++) r.add(new String[]{Limb.NAME[i], Limb.crippled(c[i]) ? "CRIPPLED" : Math.round(c[i]) + "%"});
        } else if (sub == 1) {
            int[] v = d == null ? null : vals(d);
            for (int i = 0; i < STATS.length; i++)
                r.add(new String[]{Component.translatable("specialvats.stat." + STATS[i]).getString(), v == null ? "-" : String.valueOf(v[i])});
        } else if (sub == 2) {
            for (var p : zaia.vats.Perk.values())
                r.add(new String[]{Component.translatable(p.key()).getString(), zaia.vats.ClientHooks.data.rank(p) + "/" + zaia.vats.Perk.MAX_RANK});
        } else {
            for (MobEffectInstance e : player.getActiveEffects())
                r.add(new String[]{e.getEffect().getDisplayName().getString() + (e.getAmplifier() > 0 ? " " + (e.getAmplifier() + 1) : ""), MobEffectUtil.formatDuration(e, 1f).getString()});
        }
        return r;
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
        tx += Ui.tab(g, font, "STAT", tx, ty, true) + 8;
        tx += Ui.tab(g, font, "INV", tx, ty, false) + 8;
        tx += Ui.tab(g, font, "MAP", tx, ty, false) + 8;
        Ui.tab(g, font, "CRAFT", tx, ty, false);
        Ui.line(g, px + 4, py + 18, px + pw - 4);
        int cx = px + 8, cy = py + 24;
        for (int i = 0; i < SUB.length; i++) {
            subX[i] = cx;
            int w = font.width(SUB[i]) + 6;
            g.drawString(font, SUB[i], cx + 3, cy, i == sub ? Ui.G : Ui.DIM, false);
            if (i == sub) g.fill(cx, cy + 10, cx + w, cy + 11, Ui.G);
            cx += w + 8;
        }
        List<String[]> rows = rows();
        sel = Math.max(0, Math.min(sel, Math.max(0, rows.size() - 1)));
        int ly = py + 40, lx = px + 8;
        int vis = Math.max(1, (py + ph - 26 - ly) / Ui.ROW);
        if (sel < scroll) scroll = sel;
        if (sel >= scroll + vis) scroll = sel - vis + 1;
        scroll = Math.max(0, Math.min(scroll, Math.max(0, rows.size() - vis)));
        for (int i = scroll; i < rows.size() && i < scroll + vis; i++) {
            boolean limb = sub == 0 && i >= limbBase;
            boolean bad = limb && Limb.crippled(Net.limbs[i - limbBase]);
            Ui.row(g, font, lx, ly + (i - scroll) * Ui.ROW, lw, rows.get(i)[0], rows.get(i)[1], i == sel, bad && i != sel);
        }
        if (rows.isEmpty()) g.drawString(font, sub == 3 ? "No active effects" : "-", lx + 3, ly, Ui.DIM, false);

        int rx = lx + lw + 12, rw = px + pw - 8 - rx;
        if (sub == 1 && data() == null) {
            for (FormattedCharSequence s : font.split(Component.literal("Install the SpecialVats mod to see your SPECIAL here."), rw)) { g.drawString(font, s, rx, ly, Ui.DIM, false); ly += 10; }
        } else if (sub == 0) {
            int sc = Math.max(1, Math.min(3, (ph - 80) / BodyFigure.UH));
            BodyFigure.draw(g, font, rx + (rw - BodyFigure.UW * sc) / 2, ly + 4, sc, Net.limbs, sel >= limbBase ? sel - limbBase : -1, true);
            if (sel >= limbBase) g.drawString(font, "ENTER: treat with an item", rx, py + ph - 30, Ui.DIM, false);
        } else if (sub == 1) {
            int si = Math.min(sel, STATS.length - 1);
            var d = zaia.vats.ClientHooks.data;
            BodyFigure.icon(g, si, rx, ly, 4, Ui.G);
            g.drawString(font, Component.translatable("specialvats.stat." + STATS[si]).getString().toUpperCase() + "  " + d.eff(zaia.vats.Special.values()[si]), rx + 56, ly + 4, Ui.G, false);
            g.drawString(font, "LEVEL " + d.level + "   POINTS " + d.points, rx + 56, ly + 18, Ui.DIM, false);
            int yy = ly + 56;
            for (FormattedCharSequence s : font.split(Component.translatable("specialvats.stat." + STATS[si] + ".desc"), rw)) { g.drawString(font, s, rx, yy, Ui.G, false); yy += 10; }
            if (!d.locked) g.drawString(font, "ENTER: set your SPECIAL", rx, py + ph - 30, Ui.DIM, false);
        } else if (sub == 2) {
            var d = zaia.vats.ClientHooks.data;
            var p = zaia.vats.Perk.values()[Math.min(sel, zaia.vats.Perk.values().length - 1)];
            BodyFigure.icon(g, p.special != null ? p.special.ordinal() : 7, rx, ly, 3, Ui.G);
            g.drawString(font, Component.translatable(p.key()).getString(), rx + 44, ly + 2, Ui.G, false);
            g.drawString(font, "RANK " + d.rank(p) + " / " + zaia.vats.Perk.MAX_RANK + "   POINTS " + d.points, rx + 44, ly + 14, Ui.DIM, false);
            int yy = ly + 44;
            for (FormattedCharSequence s : font.split(Component.translatable(p.descKey()), rw)) { g.drawString(font, s, rx, yy, Ui.G, false); yy += 10; }
            if (d.rank(p) < zaia.vats.Perk.MAX_RANK) g.drawString(font, "NEEDS LEVEL " + Math.max(2, zaia.vats.Perk.reqLevel(d.rank(p) + 1)), rx, yy + 6, d.level >= zaia.vats.Perk.reqLevel(d.rank(p) + 1) ? Ui.G : Ui.RED, false);
            String w = perkWhy(sel < zaia.vats.Perk.values().length ? sel : 0);
            if (w == null) g.drawString(font, "ENTER: spend 1 point", rx, py + ph - 30, Ui.G, false);
            else g.drawString(font, Component.translatable(w).getString(), rx, py + ph - 30, Ui.RED, false);
        }
        int fy = py + ph - 16;
        Ui.line(g, px + 4, fy - 3, px + pw - 4);
        double cur = Weights.carried(player.getInventory()), max = Ui.maxWeight();
        g.drawString(font, Ui.weight(cur, max), px + 8, fy, cur > max ? Ui.RED : Ui.G, false);
        String hint = "A/D page  W/S select  Enter use  Tab close";
        g.drawString(font, hint, px + pw - font.width(hint) - 8, fy, Ui.DIM, false);
        super.render(g, mx, my, pt);
    }
}

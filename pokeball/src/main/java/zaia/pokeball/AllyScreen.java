package zaia.pokeball;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.screens.inventory.AbstractContainerScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.inventory.Slot;

public class AllyScreen extends AbstractContainerScreen<AllyMenu> {
    private Button follow, stay;

    public AllyScreen(AllyMenu m, Inventory inv, Component t) {
        super(m, inv, t);
        imageWidth = 176; imageHeight = 254; inventoryLabelY = 300;
    }

    @Override protected void init() {
        super.init();
        int x = leftPos, y = topPos;
        follow = addRenderableWidget(Button.builder(Component.translatable("gui.zaiapokeball.ally.follow"), b -> press(AllyMenu.B_FOLLOW)).bounds(x + 66, y + 92, 34, 16).build());
        stay = addRenderableWidget(Button.builder(Component.translatable("gui.zaiapokeball.ally.stay"), b -> press(AllyMenu.B_STAY)).bounds(x + 101, y + 92, 34, 16).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.zaiapokeball.ally.recall"), b -> press(AllyMenu.B_RECALL)).bounds(x + 136, y + 92, 34, 16)
                .tooltip(net.minecraft.client.gui.components.Tooltip.create(Component.translatable("gui.zaiapokeball.ally.recall_tip"))).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.zaiapokeball.ally.feed"), b -> press(AllyMenu.B_FEED)).bounds(x + 28, y + 113, 40, 18).build());
        addRenderableWidget(Button.builder(Component.translatable("gui.zaiapokeball.ally.feed_all"), b -> press(AllyMenu.B_FEED_ALL)).bounds(x + 70, y + 113, 46, 18).build());
    }

    private void press(int id) { if (minecraft.gameMode != null) minecraft.gameMode.handleInventoryButtonClick(menu.containerId, id); }

    @Override protected void containerTick() {
        super.containerTick();
        boolean st = menu.data.get(6) == 1;
        follow.active = st; stay.active = !st;
    }

    @Override protected void renderBg(GuiGraphics g, float pt, int mx, int my) {
        int x = leftPos, y = topPos, w = imageWidth, h = imageHeight;
        g.fill(x, y, x + w, y + h, 0xFF000000);
        g.fill(x + 1, y + 1, x + w - 1, y + h - 1, 0xFFFFFFFF);
        g.fill(x + 3, y + 3, x + w - 1, y + h - 1, 0xFF555555);
        g.fill(x + 3, y + 3, x + w - 3, y + h - 3, 0xFFC6C6C6);
        for (Slot s : menu.slots) {
            g.fill(x + s.x - 1, y + s.y - 1, x + s.x + 17, y + s.y + 17, 0xFF373737);
            g.fill(x + s.x, y + s.y, x + s.x + 17, y + s.y + 17, 0xFFFFFFFF);
            g.fill(x + s.x, y + s.y, x + s.x + 16, y + s.y + 16, 0xFF8B8B8B);
        }
        g.fill(x + 8, y + 16, x + 60, y + 90, 0xFF000000);
        g.fill(x + 9, y + 17, x + 59, y + 89, 0xFF2B2F36);
        if (menu.mob != null) { LivingEntity le = menu.mob;
            float hgt = Math.max(0.5f, le.getBbHeight()), wid = Math.max(0.5f, le.getBbWidth());
            int scale = (int) Math.max(6, Math.min(34, Math.min(60f / hgt, 40f / wid)));
            try { InventoryScreen.renderEntityInInventoryFollowsMouse(g, x + 34, y + 84, scale, x + 34 - mx, y + 50 - my, le); } catch (Throwable ignored) { }
        }
        int hp = menu.data.get(0), max = Math.max(1, menu.data.get(1)), life = menu.data.get(4);
        bar(g, x + 66, y + row(0) + 11, hp, max, 0xFFD04040);
        bar(g, x + 66, y + row(1) + 11, menu.data.get(8), Ally.MAX_UP, 0xFFE8A020);
        bar(g, x + 66, y + row(2) + 11, menu.data.get(9), Ally.MAX_UP, 0xFF3AA0E0);
        bar(g, x + 66, y + row(3) + 11, life, Ally.MAX_LIFE / 20, life < Ally.DAY / 20 ? 0xFFD04040 : 0xFF4CAF50);
        for (int i = 0; i < 4; i++) {
            g.pose().pushPose();
            g.pose().translate(x + 66, y + row(i) - 2, 0);
            g.pose().scale(0.7f, 0.7f, 1f);
            g.renderItem(UP[i], 0, 0);
            g.pose().popPose();
        }
    }

    /** upgrade items, in stat row order: HP, damage, speed, life */
    private static final net.minecraft.world.item.ItemStack[] UP = {
            new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.GOLD_INGOT), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.DIAMOND),
            new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.SUGAR), new net.minecraft.world.item.ItemStack(net.minecraft.world.item.Items.BREAD)};
    private static int row(int i) { return 16 + i * 19; }

    private void bar(GuiGraphics g, int x, int y, int v, int max, int col) {
        g.fill(x, y, x + 102, y + 4, 0xFF000000);
        g.fill(x + 1, y + 1, x + 1 + 100 * Math.max(0, Math.min(v, max)) / Math.max(1, max), y + 3, col);
    }

    @Override protected void renderLabels(GuiGraphics g, int mx, int my) {
        g.drawString(font, Component.literal(title.getString() + "  Lv " + menu.data.get(5)), 8, 6, 0x404040, false);
        int dmg = menu.data.get(2);
        stat(g, 0, Component.translatable("gui.zaiapokeball.ally.hp", menu.data.get(0), menu.data.get(1)), menu.data.get(7));
        stat(g, 1, dmg < 0 ? Component.translatable("gui.zaiapokeball.ally.nodmg") : Component.translatable("gui.zaiapokeball.ally.dmg", String.format("%.1f", dmg / 10.0)), dmg < 0 ? -1 : menu.data.get(8));
        stat(g, 2, Component.translatable("gui.zaiapokeball.ally.spd", String.format("%.2f", menu.data.get(3) / 1000.0)), menu.data.get(9));
        stat(g, 3, Component.translatable("gui.zaiapokeball.ally.life", String.format("%.1f", menu.data.get(4) * 20.0 / Ally.DAY)), -1);
        g.drawString(font, Component.translatable("gui.zaiapokeball.ally.gun"), 28, 143, 0x404040, false);
        g.drawString(font, Component.translatable("gui.zaiapokeball.ally.ammo"), 104, 143, 0x404040, false);
        int st = weaponStatus();
        if (st >= 0) g.drawString(font, Component.translatable("gui.zaiapokeball.ally.gun_st" + st), 8, 160, st == 0 || st == 4 ? 0x2E7D32 : 0xC62828, false);
    }

    private void stat(GuiGraphics g, int i, Component label, int lv) {
        g.drawString(font, label, 80, row(i), 0x404040, false);
        if (lv < 0) return;
        String t = lv >= Ally.MAX_UP ? "MAX" : lv + "/" + Ally.MAX_UP;
        g.drawString(font, t, 168 - font.width(t), row(i), lv >= Ally.MAX_UP ? 0x2E7D32 : 0x606060, false);
    }

    private int weaponStatus() {
        var w = menu.slots.get(1).getItem();
        var a = menu.slots.get(2).getItem();
        if (Guns.isGun(w)) return Guns.status(w, a);
        if (Weapons.isBow(w)) return Weapons.isArrow(a) || w.getEnchantmentLevel(net.minecraft.world.item.enchantment.Enchantments.INFINITY_ARROWS) > 0 ? 0 : 5;
        if (Weapons.isMelee(w)) return 4;
        return -1;
    }

    private java.util.List<Component> upTip(int i) {
        var out = new java.util.ArrayList<Component>();
        int lv = i == 0 ? menu.data.get(7) : i == 1 ? menu.data.get(8) : i == 2 ? menu.data.get(9) : -1;
        if (i == 1 && menu.data.get(2) < 0) { out.add(Component.translatable("gui.zaiapokeball.ally.up_nodmg")); return out; }
        out.add(i == 3 ? Component.translatable("gui.zaiapokeball.ally.up_life", Ally.MAX_LIFE / Ally.DAY) : Component.translatable(i == 0 ? "gui.zaiapokeball.ally.up_hp" : i == 1 ? "gui.zaiapokeball.ally.up_dmg" : "gui.zaiapokeball.ally.up_spd"));
        if (lv >= 0) out.add(lv >= Ally.MAX_UP ? Component.translatable("gui.zaiapokeball.ally.up_max").withStyle(net.minecraft.ChatFormatting.GREEN)
                : Component.translatable("gui.zaiapokeball.ally.up_lvl", lv, Ally.MAX_UP).withStyle(net.minecraft.ChatFormatting.GRAY));
        out.add(Component.translatable("gui.zaiapokeball.ally.up_how").withStyle(net.minecraft.ChatFormatting.DARK_GRAY));
        return out;
    }

    @Override public void render(GuiGraphics g, int mx, int my, float pt) {
        renderBackground(g);
        super.render(g, mx, my, pt);
        if (hoveredSlot != null && hoveredSlot.index == 1 && !hoveredSlot.hasItem())
            g.renderTooltip(font, Component.translatable("gui.zaiapokeball.ally.gun_tip"), mx, my);
        else if (hoveredSlot != null && hoveredSlot.index >= 2 && hoveredSlot.index < 2 + Guns.AMMO_SLOTS && !hoveredSlot.hasItem())
            g.renderTooltip(font, Component.translatable("gui.zaiapokeball.ally.ammo_tip"), mx, my);
        else if (hoveredSlot != null && hoveredSlot.index == 0 && !hoveredSlot.hasItem())
            g.renderComponentTooltip(font, java.util.List.of(Component.translatable("gui.zaiapokeball.ally.feed_tip1"), Component.translatable("gui.zaiapokeball.ally.feed_tip2")), mx, my);
        else {
            int rx = mx - leftPos, ry = my - topPos;
            int hit = -1;
            for (int i = 0; i < 4; i++) if (rx >= 64 && rx <= 170 && ry >= row(i) - 2 && ry < row(i) + 16) hit = i;
            if (hit >= 0 && hoveredSlot == null) g.renderComponentTooltip(font, upTip(hit), mx, my);
            else renderTooltip(g, mx, my);
        }
    }
}

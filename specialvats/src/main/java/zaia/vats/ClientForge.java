package zaia.vats;

import net.minecraft.client.Minecraft;
import net.minecraft.client.player.LocalPlayer;
import net.minecraft.network.chat.Component;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.client.event.InputEvent;
import net.minecraftforge.client.event.ScreenEvent;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

/** Keys, lock-on aiming, scroll to change body part. */
@Mod.EventBusSubscriber(modid = "specialvats", value = Dist.CLIENT, bus = Mod.EventBusSubscriber.Bus.FORGE)
public final class ClientForge {

    @SubscribeEvent
    public static void tick(TickEvent.ClientTickEvent e) {
        if (e.phase != TickEvent.Phase.END) return;
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null) { ClientHooks.lockTarget = -1; return; }
        while (Keys.PERKS.consumeClick()) if (mc.screen == null) mc.setScreen(new PerkScreen());
        while (Keys.VATS.consumeClick()) if (mc.screen == null) toggle(mc, p);

        if (ClientHooks.lockTarget >= 0) {
            Entity t = mc.level.getEntity(ClientHooks.lockTarget);
            if (!(t instanceof LivingEntity le) || !le.isAlive()) { ClientHooks.lockTarget = -1; return; }
            if (mc.screen != null) return;
            Vec3 aim = le.position().add(0, le.getBbHeight() * ClientHooks.lockPart.frac, 0);
            Vec3 d = aim.subtract(p.getEyePosition());
            float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
            float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
            p.setYRot(yaw); p.setXRot(pitch);
            p.yRotO = yaw; p.xRotO = pitch;
        }
    }

    private static void toggle(Minecraft mc, LocalPlayer p) {
        SpecialData d = ClientHooks.data;
        if (!d.locked) { p.displayClientMessage(Component.translatable("specialvats.why.locked"), true); return; }
        if (ClientHooks.lockTarget >= 0) {
            ClientHooks.lockTarget = -1;
            Net.CH.sendToServer(new Net.VatsSet(-1, 0));
            return;
        }
        double range = d.vatsRange();
        Vec3 eye = p.getEyePosition(), look = p.getViewVector(1f);
        LivingEntity best = null;
        double bestDot = Math.cos(Math.toRadians(35));
        for (LivingEntity le : mc.level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range), x -> x != p && x.isAlive() && !(x instanceof Player))) {
            if (p.distanceTo(le) > range || !p.hasLineOfSight(le)) continue;
            Vec3 to = le.position().add(0, le.getBbHeight() * 0.6, 0).subtract(eye).normalize();
            double dot = look.dot(to);
            if (dot > bestDot) { bestDot = dot; best = le; }
        }
        if (best == null) { p.displayClientMessage(Component.translatable("specialvats.notarget"), true); return; }
        ClientHooks.lockTarget = best.getId();
        Net.CH.sendToServer(new Net.VatsSet(best.getId(), ClientHooks.lockPart.ordinal()));
    }

    @SubscribeEvent
    public static void scroll(InputEvent.MouseScrollingEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (ClientHooks.lockTarget < 0 || mc.screen != null) return;
        e.setCanceled(true);
        ClientHooks.lockPart = VatsPart.of(ClientHooks.lockPart.ordinal() + (e.getScrollDelta() > 0 ? -1 : 1));
        Net.CH.sendToServer(new Net.VatsSet(ClientHooks.lockTarget, ClientHooks.lockPart.ordinal()));
    }

    /** click the SPECIAL strip in the inventory to open the perk screen */
    @SubscribeEvent
    public static void click(ScreenEvent.MouseButtonPressed.Pre e) {
        if (e.getScreen() instanceof net.minecraft.client.gui.screens.inventory.InventoryScreen s && e.getButton() == 0 && InvOverlay.inStrip(s, e.getMouseX(), e.getMouseY())) {
            Minecraft.getInstance().setScreen(new PerkScreen());
            e.setCanceled(true);
        }
    }
}

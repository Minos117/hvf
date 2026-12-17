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
        if (p == null || mc.level == null) { ClientHooks.reset(); return; }
        while (Keys.PERKS.consumeClick()) if (mc.screen == null) mc.setScreen(new PerkScreen());
        while (Keys.VATS.consumeClick()) if (mc.screen == null) vKey(mc, p);
        while (Keys.CONFIRM.consumeClick()) if (mc.screen == null && ClientHooks.vats && !ClientHooks.firing) confirm(p);
        if (!ClientHooks.vats) return;
        mc.options.keyAttack.setDown(false);
        mc.options.keyUse.setDown(false);
        // Fallout 4 style navigation: A/D (or arrows) switch target, W/S (or the wheel) switch body part, Space fires the queue
        boolean l = false, r = false, u = false, dn = false, jump = false;
        while (mc.options.keyLeft.consumeClick()) l = true;
        while (mc.options.keyRight.consumeClick()) r = true;
        while (mc.options.keyUp.consumeClick()) u = true;
        while (mc.options.keyDown.consumeClick()) dn = true;
        while (mc.options.keyJump.consumeClick()) jump = true;
        for (var k : new net.minecraft.client.KeyMapping[]{mc.options.keyLeft, mc.options.keyRight, mc.options.keyUp, mc.options.keyDown, mc.options.keyJump, mc.options.keyShift, mc.options.keySprint}) k.setDown(false);
        if (!ClientHooks.firing) {
            if (l) pickNext(mc, p, ClientHooks.data, true, -1);
            if (r) pickNext(mc, p, ClientHooks.data, true, 1);
            if (u) { ClientHooks.lockPart = VatsPart.of(ClientHooks.lockPart.ordinal() - 1); ClientHooks.sound(Snd.LOCK.get(), 1.4f); }
            if (dn) { ClientHooks.lockPart = VatsPart.of(ClientHooks.lockPart.ordinal() + 1); ClientHooks.sound(Snd.LOCK.get(), 1.4f); }
            if (jump) confirm(p);
        }
        // forget dead targets
        ClientHooks.queue.removeIf(q -> !(mc.level.getEntity(q[0]) instanceof LivingEntity le) || !le.isAlive());
        if (ClientHooks.lockTarget >= 0 && !(mc.level.getEntity(ClientHooks.lockTarget) instanceof LivingEntity t && t.isAlive())) ClientHooks.lockTarget = -1;
        if (ClientHooks.lockTarget < 0 && !ClientHooks.firing) pickNext(mc, p, ClientHooks.data, false, 1);
    }

    private static float camYaw, camPitch;
    private static boolean camInit;

    /** the VATS camera has its own angles: the mouse cannot move it, so nothing shakes. Smoothly swings to the target, then stays put. */
    @SubscribeEvent
    public static void frame(TickEvent.RenderTickEvent e) {
        if (e.phase != TickEvent.Phase.START) return;
        if (!ClientHooks.vats || ClientHooks.lockTarget < 0) { camInit = false; return; }
        Minecraft mc = Minecraft.getInstance();
        LocalPlayer p = mc.player;
        if (p == null || mc.level == null || mc.screen != null || mc.isPaused()) return;
        if (!(mc.level.getEntity(ClientHooks.lockTarget) instanceof LivingEntity le) || !le.isAlive()) return;
        if (!camInit) { camYaw = p.getYRot(); camPitch = p.getXRot(); camInit = true; }
        float pt = e.renderTickTime;
        Vec3 aim = ClientHooks.lockPart.point(le, pt);
        Vec3 d = aim.subtract(p.getEyePosition(pt));
        float yaw = (float) Math.toDegrees(Math.atan2(-d.x, d.z));
        float pitch = (float) -Math.toDegrees(Math.atan2(d.y, Math.hypot(d.x, d.z)));
        // aim at the centre of the body (not the chosen part) so switching parts moves only the marker, never the view
        Vec3 c = VatsPart.TORSO.point(le, pt).subtract(p.getEyePosition(pt));
        yaw = (float) Math.toDegrees(Math.atan2(-c.x, c.z));
        pitch = (float) -Math.toDegrees(Math.atan2(c.y, Math.hypot(c.x, c.z)));
        float k = 0.18f;
        float dy = net.minecraft.util.Mth.wrapDegrees(yaw - camYaw), dp = pitch - camPitch;
        camYaw += Math.abs(dy) < 0.05f ? dy : dy * k;
        camPitch += Math.abs(dp) < 0.05f ? dp : dp * k;
        p.setYRot(camYaw); p.setXRot(camPitch);
        p.yRotO = camYaw; p.xRotO = camPitch;
    }

    @SubscribeEvent
    public static void angles(net.minecraftforge.client.event.ViewportEvent.ComputeCameraAngles e) {
        if (!ClientHooks.vats || !camInit || ClientHooks.lockTarget < 0) return;
        Minecraft mc = Minecraft.getInstance();
        if (mc.options.getCameraType() != net.minecraft.client.CameraType.FIRST_PERSON) return;
        e.setYaw(camYaw); e.setPitch(camPitch);
    }

    private static double zoomFov = -1;

    /** VATS zooms in until the locked target fills about half the screen height, so its body parts are far apart and easy to pick */
    @SubscribeEvent
    public static void fov(net.minecraftforge.client.event.ViewportEvent.ComputeFov e) {
        if (!e.usedConfiguredFov()) return;
        double base = e.getFOV();
        Minecraft mc = Minecraft.getInstance();
        if (!ClientHooks.vats || mc.player == null || mc.level == null) { zoomFov = -1; return; }
        double want = base;
        if (ClientHooks.lockTarget >= 0 && mc.level.getEntity(ClientHooks.lockTarget) instanceof LivingEntity le && le.isAlive()) {
            double d = Math.max(1.5, mc.player.getEyePosition().distanceTo(le.position().add(0, le.getBbHeight() / 2, 0)));
            double h = Math.max(0.9, le.getBbHeight());
            want = Math.toDegrees(2 * Math.atan((h / 0.5) / (2 * d)));
            want = Math.max(6, Math.min(base, want));
        }
        zoomFov = zoomFov < 0 ? base : zoomFov + (want - zoomFov) * 0.12;
        e.setFOV(Math.min(base, zoomFov));
    }

    /** in VATS the mouse never reaches the game or TACZ: left click = add shot to queue, right click = remove last */
    @SubscribeEvent(priority = net.minecraftforge.eventbus.api.EventPriority.HIGHEST)
    public static void mouse(InputEvent.MouseButton.Pre e) {
        Minecraft mc = Minecraft.getInstance();
        if (!ClientHooks.vats || mc.screen != null || mc.player == null) return;
        if (e.getButton() > 1) { e.setCanceled(true); return; }
        e.setCanceled(true);
        if (e.getAction() != 1 || ClientHooks.firing) return;      // act on press only
        if (e.getButton() == 0) addShot(mc.player);
        else if (!ClientHooks.queue.isEmpty()) {
            ClientHooks.queue.remove(ClientHooks.queue.size() - 1);
            ClientHooks.sound(Snd.REMOVE.get(), 1.0f);
        }
    }

    @SubscribeEvent
    public static void interact(InputEvent.InteractionKeyMappingTriggered e) {
        if (!ClientHooks.vats) return;
        e.setCanceled(true);
        e.setSwingHand(false);
    }

    private static void addShot(LocalPlayer p) {
        SpecialData d = ClientHooks.data;
        if (ClientHooks.lockTarget < 0) { p.displayClientMessage(Component.translatable("specialvats.notarget"), true); return; }
        if (ClientHooks.queue.size() >= 12) { p.displayClientMessage(Component.translatable("specialvats.queue.full"), true); return; }
        if (ClientHooks.queuedCost() + d.vatsCost(ClientHooks.lockPart) > d.ap) { p.displayClientMessage(Component.translatable("specialvats.noap"), true); return; }
        ClientHooks.queue.add(new int[]{ClientHooks.lockTarget, ClientHooks.lockPart.ordinal()});
        ClientHooks.sound(Snd.QUEUE.get(), 1.0f + 0.05f * ClientHooks.queue.size());
    }

    private static void confirm(LocalPlayer p) {
        if (ClientHooks.queue.isEmpty()) { p.displayClientMessage(Component.translatable("specialvats.queue.empty"), true); return; }
        int n = ClientHooks.queue.size();
        int[] t = new int[n], pt = new int[n];
        for (int i = 0; i < n; i++) { t[i] = ClientHooks.queue.get(i)[0]; pt[i] = ClientHooks.queue.get(i)[1]; }
        ClientHooks.sound(Snd.CONFIRM.get(), 1.0f);
        Net.CH.sendToServer(new Net.VatsExec(t, pt));
    }

    private static void vKey(Minecraft mc, LocalPlayer p) {
        SpecialData d = ClientHooks.data;
        if (ClientHooks.firing) return;
        if (!d.locked) { p.displayClientMessage(Component.translatable("specialvats.why.locked"), true); return; }
        if (ClientHooks.vats) {
            if (net.minecraft.client.gui.screens.Screen.hasShiftDown()) { Net.CH.sendToServer(new Net.VatsEnter(false)); ClientHooks.onEnd(); }
            else pickNext(mc, p, d, true, 1);
            return;
        }
        ClientHooks.vats = true;
        ClientHooks.queue.clear();
        ClientHooks.lockTarget = -1;
        Net.CH.sendToServer(new Net.VatsEnter(true));
        ClientHooks.sound(Snd.ENTER.get(), 1.0f);
        pickNext(mc, p, d, false, 1);
    }

    /** choose the target nearest to the crosshair (first), or the next one by angle (cycle) */
    private static void pickNext(Minecraft mc, LocalPlayer p, SpecialData d, boolean cycle, int dir) {
        double range = d.vatsRange();
        Entity cur = cycle ? mc.level.getEntity(ClientHooks.lockTarget) : null;
        double base = cur == null ? p.getYRot() : yawTo(p, cur);
        LivingEntity next = null, first = null;
        double nextDiff = 1e9, firstDiff = 1e9;
        for (LivingEntity le : mc.level.getEntitiesOfClass(LivingEntity.class, p.getBoundingBox().inflate(range), x -> x != p && x != cur && x.isAlive() && !(x instanceof Player))) {
            if (p.distanceTo(le) > range || !p.hasLineOfSight(le)) continue;
            double diff = dir * net.minecraft.util.Mth.wrapDegrees(yawTo(p, le) - base);
            if (!cycle) { double a = Math.abs(diff); if (a < firstDiff) { firstDiff = a; first = le; } continue; }
            if (diff > 0 && diff < nextDiff) { nextDiff = diff; next = le; }
            if (diff < firstDiff) { firstDiff = diff; first = le; }
        }
        LivingEntity pick = cycle && next != null ? next : first;
        if (pick == null) { if (cycle) p.displayClientMessage(Component.translatable("specialvats.notarget"), true); return; }
        if (ClientHooks.lockTarget != pick.getId()) ClientHooks.sound(Snd.LOCK.get(), 1.0f);
        ClientHooks.lockTarget = pick.getId();
    }

    private static double yawTo(LocalPlayer p, Entity t) {
        Vec3 v = t.position().add(0, t.getBbHeight() * 0.6, 0).subtract(p.getEyePosition());
        return Math.toDegrees(Math.atan2(-v.x, v.z));
    }

    @SubscribeEvent
    public static void scroll(InputEvent.MouseScrollingEvent e) {
        Minecraft mc = Minecraft.getInstance();
        if (!ClientHooks.vats || mc.screen != null) return;
        e.setCanceled(true);
        if (!ClientHooks.firing) ClientHooks.lockPart = VatsPart.of(ClientHooks.lockPart.ordinal() + (e.getScrollDelta() > 0 ? -1 : 1));
    }

    /** no walking, jumping or sprinting while aiming in VATS (time is slowed, the player stands still) */
    @SubscribeEvent
    public static void freeze(net.minecraftforge.client.event.MovementInputUpdateEvent e) {
        if (!ClientHooks.vats && !ClientHooks.firing) return;
        var in = e.getInput();
        in.forwardImpulse = 0; in.leftImpulse = 0; in.up = false; in.down = false; in.left = false; in.right = false; in.jumping = false; in.shiftKeyDown = false;
        e.getEntity().setSprinting(false);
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

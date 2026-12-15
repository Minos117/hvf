package zaia.vats;

import com.tacz.guns.api.entity.IGunOperator;
import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
import com.tacz.guns.api.item.IGun;
import com.tacz.guns.api.event.common.GunShootEvent;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.LivingEntity;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.LogicalSide;

/** TACZ bridge. Only registered when TACZ is installed (see SpecialVats). Verified against TACZ 1.2.0 event classes. */
public class TaczHooks {
    public static boolean holdsGun(ServerPlayer p) { return IGun.getIGunOrNull(p.getMainHandItem()) != null; }

    /** fires the held gun through TACZ's own API (same call TACZ uses for player shots); returns the ShootResult name */
    public static String fire(ServerPlayer p, float pitch, float yaw) {
        IGunOperator op = IGunOperator.fromLivingEntity(p);
        op.aim(true);            // scoped guns (snipers) shoot through their aiming system, so keep them aimed down sights
        String n = op.shoot(() -> pitch, () -> yaw).name();
        if (n.equals("NEED_BOLT")) op.bolt();
        else if (n.equals("NOT_DRAW")) op.draw(p::getMainHandItem);
        return n;
    }

    public static void unaim(ServerPlayer p) { IGunOperator.fromLivingEntity(p).aim(false); }

    public static void reload(ServerPlayer p) { IGunOperator.fromLivingEntity(p).reload(); }

    public static boolean reloading(ServerPlayer p) {
        return IGunOperator.fromLivingEntity(p).getSynReloadState().getStateType().isReloading();
    }

    /** a VATS shot costs AP when it is actually fired */
    @SubscribeEvent
    public void shoot(GunShootEvent e) {
        // in VATS selection a normal trigger pull must not fire: TACZ reads the mouse itself, so block it here
        if (e.getLogicalSide() == LogicalSide.CLIENT) {
            if (net.minecraftforge.fml.loading.FMLEnvironment.dist.isClient() && ClientHooks.vats && !ClientHooks.firing) e.setCanceled(true);
            return;
        }
        if (!(e.getShooter() instanceof ServerPlayer p)) return;
        if (!Vats.executing(p)) { if (Vats.active(p)) e.setCanceled(true); return; }
        SpecialData d = SpecialData.of(p);
        if (d == null) return;
        Vats.markShot(p);
        Net.vatsShot(p);
        int[] sh = Vats.shot(p);
        if (sh != null) d.ap = Math.max(0, d.ap - d.vatsCost(VatsPart.of(sh[1])));
    }

    /** hit roll and body-part damage for the VATS target */
    @SubscribeEvent
    public void hurt(EntityHurtByGunEvent.Pre e) {
        if (e.getLogicalSide() != LogicalSide.SERVER || !(e.getAttacker() instanceof ServerPlayer p)) return;
        int[] sh = Vats.shot(p);
        SpecialData d = SpecialData.of(p);
        if (sh == null || d == null || !(e.getHurtEntity() instanceof LivingEntity t) || t.getId() != sh[0]) return;
        VatsPart part = VatsPart.of(sh[1]);
        e.setBaseAmount(e.getBaseAmount() * d.vatsDmg(part));
        switch (part) {
            case LLEG, RLEG -> t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 2));
            case LARM, RARM -> t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 0));
            default -> { }
        }
    }
}

package zaia.vats;

import com.tacz.guns.api.event.common.EntityHurtByGunEvent;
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
    /** every shot while locked costs AP; not enough AP cancels the shot */
    @SubscribeEvent
    public void shoot(GunShootEvent e) {
        if (e.getLogicalSide() != LogicalSide.SERVER || !(e.getShooter() instanceof ServerPlayer p)) return;
        Vats.Lock l = Vats.get(p);
        SpecialData d = SpecialData.of(p);
        if (l == null || d == null) return;
        int cost = d.vatsCost(l.part());
        if (d.ap < cost) {
            e.setCanceled(true);
            Vats.msg(p, "specialvats.noap");
            return;
        }
        d.ap -= cost;
    }

    /** hit roll and body-part damage for the locked target */
    @SubscribeEvent
    public void hurt(EntityHurtByGunEvent.Pre e) {
        if (e.getLogicalSide() != LogicalSide.SERVER || !(e.getAttacker() instanceof ServerPlayer p)) return;
        Vats.Lock l = Vats.get(p);
        SpecialData d = SpecialData.of(p);
        if (l == null || d == null || !(e.getHurtEntity() instanceof LivingEntity t) || t.getId() != l.target()) return;
        float hit = d.vatsHit(l.part(), p.distanceTo(t));
        if (p.getRandom().nextFloat() > hit) {
            e.setCanceled(true);
            p.displayClientMessage(Component.translatable("specialvats.miss"), true);
            return;
        }
        e.setBaseAmount(e.getBaseAmount() * d.vatsDmg(l.part()));
        switch (l.part()) {
            case LEGS -> t.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 80, 2));
            case ARMS -> t.addEffect(new MobEffectInstance(MobEffects.WEAKNESS, 120, 0));
            default -> { }
        }
    }
}

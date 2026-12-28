package zaia.survival;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.effect.MobEffects;
import net.minecraft.world.entity.EquipmentSlot;

/** deep water: pressure damage past 20 blocks, thinner air without a helmet, decompression sickness when you rise too fast */
final class Pressure {
    private Pressure() { }

    /** water blocks above the player's eyes, including the eye block; 0 when the head is dry */
    static int depth(ServerPlayer p) {
        if (!p.isEyeInFluid(FluidTags.WATER)) return 0;
        BlockPos.MutableBlockPos m = new BlockPos.MutableBlockPos(p.getX(), p.getEyeY(), p.getZ());
        int d = 0, top = 0;
        while (d < 90) { // look through rock ledges, stop at open air, so overhangs do not fake a shallow dive
            var st = p.level().getBlockState(m);
            if (p.level().getFluidState(m).is(FluidTags.WATER)) top = d + 1;
            else if (st.isAir()) break;
            m.move(0, 1, 0); d++;
        }
        return top;
    }

    static boolean helmet(ServerPlayer p) { return p.getItemBySlot(EquipmentSlot.HEAD).is(ZaiaSurvival.HELMET.get()); }
    static boolean suit(ServerPlayer p) { return p.getItemBySlot(EquipmentSlot.CHEST).is(ZaiaSurvival.SUIT.get()); }

    /** each piece takes 35% off the pressure */
    static float protection(ServerPlayer p) { return (helmet(p) ? 0.35f : 0f) + (suit(p) ? 0.35f : 0f); }

    /** once per second from Body.tick; returns the depth for the HUD */
    static int tick(ServerPlayer p) {
        int depth = depth(p);
        if (!Cfg.PRESSURE || p.isCreative() || p.isSpectator()) return depth;
        CompoundTag t = Body.tag(p);
        float prot = protection(p);
        boolean helmet = helmet(p);
        int start = (int) Cfg.PRESSURE_START;
        if (depth > 0 && helmet && !net.minecraft.world.effect.MobEffectUtil.hasWaterBreathing(p) && p.getAirSupply() < p.getMaxAirSupply()) p.setAirSupply(Math.min(p.getMaxAirSupply(), p.getAirSupply() + 14)); // slower drain
        int sec = t.getInt("psec") + 1;
        t.putInt("psec", sec);
        if (depth > start) {
            float over = depth - start;
            if (!helmet && !net.minecraft.world.effect.MobEffectUtil.hasWaterBreathing(p)) p.setAirSupply(Math.max(-19, p.getAirSupply() - 20)); // twice the air use
            if (sec % 2 == 0) {
                float dmg = (0.5f + over / 10f) * (1f - prot);
                if (dmg >= 0.5f) Body.hurt(p, p.damageSources().generic(), dmg);
            }
            if (depth > start + 20 && prot < 0.7f) Body.effect(p, MobEffects.DARKNESS, 0);
            if (sec % 10 == 0) p.level().playSound(null, p.blockPosition(), SoundEvents.CONDUIT_AMBIENT, SoundSource.PLAYERS, 0.7f, 0.5f);
            if (!t.getBoolean("pwarn")) { t.putBoolean("pwarn", true); p.displayClientMessage(Component.literal("The pressure hurts - a helmet and a pressure suit help"), true); }
        } else if (depth == 0) t.putBoolean("pwarn", false);
        // surfacing too fast from deep water: decompression sickness
        int dmax = t.getInt("dmax"), dts = t.getInt("dts");
        if (depth >= dmax) { dmax = depth; dts = 0; t.putDouble("dy", p.getY()); }
        else if (++dts > 10) { dmax = depth; dts = 0; }
        if (Cfg.ILLNESS && dmax >= 30 && depth <= dmax - 25 && p.getY() >= t.getDouble("dy") + 20 && dts <= 10) {
            if (p.getRandom().nextFloat() < 1f - prot) Illness.infect(p, Illness.BENDS);
            dmax = depth; dts = 0;
        }
        t.putInt("dmax", dmax); t.putInt("dts", dts);
        return depth;
    }
}

package zaia.pokeball;

import net.minecraft.core.particles.ParticleTypes;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.damagesource.DamageSource;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.enchantment.EnchantmentHelper;
import net.minecraft.world.item.enchantment.Enchantments;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.Level;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * One trigger pull of a TACZ gun fired by a mob or a drone, done as instant rays:
 * shotguns send several pellets in a cone, launchers explode where they hit,
 * and the gun's enchantments count (power/sharpness/smite..., flame/fire aspect, punch/knockback, piercing, multishot).
 */
final class Shot {
    /** what the gun's TACZ data says about one shot */
    record Spec(float damage, int pellets, float spread, float knockback, int pierce,
                boolean explode, float radius, boolean breakBlocks, boolean ignite, int igniteSeconds) {
        static Spec plain(float dmg) { return new Spec(dmg, 1, 1f, 0f, 0, false, 0f, false, false, 0); }
    }

    static final double RANGE = 48;

    /**
     * @param shooter  the entity the rays start from (the mob or the drone)
     * @param user     who the enchantments and post-hit effects belong to, may be null (drone)
     * @param friendly entities the rays pass through (owner, allies)
     */
    static void fire(ServerLevel l, Entity shooter, LivingEntity user, ItemStack gun, Spec s, Vec3 from, LivingEntity target,
                     DamageSource src, DamageSource blast, Predicate<Entity> friendly) {
        int power = gun.getEnchantmentLevel(Enchantments.POWER_ARROWS);
        int punch = gun.getEnchantmentLevel(Enchantments.PUNCH_ARROWS) + gun.getEnchantmentLevel(Enchantments.KNOCKBACK);
        int fire = Math.max(gun.getEnchantmentLevel(Enchantments.FLAMING_ARROWS) > 0 ? 5 : 0, gun.getEnchantmentLevel(Enchantments.FIRE_ASPECT) * 4);
        if (s.ignite()) fire = Math.max(fire, Math.max(2, s.igniteSeconds()));
        int pierce = s.pierce() + gun.getEnchantmentLevel(Enchantments.PIERCING);
        int pellets = Math.max(1, s.pellets()) + (gun.getEnchantmentLevel(Enchantments.MULTISHOT) > 0 ? 2 : 0);
        float per = s.damage() * (1f + 0.25f * power);
        Vec3 aim = target.position().add(0, target.getBbHeight() * 0.6, 0).subtract(from).normalize();
        float spread = pellets > 1 ? Math.max(2f, s.spread()) : Math.min(1.5f, s.spread());
        int trail = pellets > 4 ? 3 : 8;
        for (int i = 0; i < pellets; i++) {
            Vec3 dir = cone(aim, spread, l);
            Vec3 end = from.add(dir.scale(RANGE));
            var block = l.clip(new ClipContext(from, end, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, shooter));
            double maxD = block.getType() == HitResult.Type.MISS ? RANGE : block.getLocation().distanceTo(from);
            Vec3 impact = from.add(dir.scale(maxD));
            int left = pierce + 1;
            for (Hit h : hits(l, shooter, from, dir, maxD, friendly)) {
                LivingEntity v = h.e();
                float d = per + EnchantmentHelper.getDamageBonus(gun, v.getMobType());
                v.invulnerableTime = 0;
                if (v.hurt(src, d)) {
                    if (fire > 0) v.setSecondsOnFire(fire);
                    float kb = punch * 0.5f + s.knockback() * 0.3f;
                    if (kb > 0) v.knockback(kb, -dir.x, -dir.z);
                    if (user != null) EnchantmentHelper.doPostDamageEffects(user, v);
                }
                impact = h.at();
                if (--left <= 0) break;
            }
            // tracer
            Vec3 path = impact.subtract(from);
            for (int k = 1; k <= trail; k++) {
                Vec3 p = from.add(path.scale(k / (double) trail));
                l.sendParticles(s.explode() ? ParticleTypes.SMOKE : ParticleTypes.CRIT, p.x, p.y, p.z, 1, 0, 0, 0, 0);
            }
            if (s.explode() && s.radius() > 0)
                l.explode(shooter, blast, null, impact.x, impact.y, impact.z, s.radius(), s.ignite(),
                        s.breakBlocks() ? Level.ExplosionInteraction.TNT : Level.ExplosionInteraction.NONE);
        }
        l.sendParticles(ParticleTypes.SMOKE, from.x, from.y, from.z, 3, 0.05, 0.05, 0.05, 0.01);
    }

    private record Hit(LivingEntity e, Vec3 at, double d) { }

    private static List<Hit> hits(ServerLevel l, Entity shooter, Vec3 from, Vec3 dir, double maxD, Predicate<Entity> friendly) {
        Vec3 end = from.add(dir.scale(maxD));
        List<Hit> out = new ArrayList<>();
        for (Entity e : l.getEntities(shooter, new AABB(from, end).inflate(1), x -> x instanceof LivingEntity le && le.isAlive() && !x.isSpectator() && !friendly.test(x))) {
            Optional<Vec3> at = e.getBoundingBox().inflate(0.3).clip(from, end);
            at.ifPresent(p -> out.add(new Hit((LivingEntity) e, p, p.distanceToSqr(from))));
        }
        out.sort((a, b) -> Double.compare(a.d(), b.d()));
        return out;
    }

    private static Vec3 cone(Vec3 aim, float deg, ServerLevel l) {
        double r = Math.toRadians(deg);
        return aim.add(l.random.nextGaussian() * r * 0.5, l.random.nextGaussian() * r * 0.5, l.random.nextGaussian() * r * 0.5).normalize();
    }

    private Shot() { }
}

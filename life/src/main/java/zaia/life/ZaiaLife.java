package zaia.life;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.animal.Animal;
import net.minecraft.world.entity.TamableAnimal;
import net.minecraft.world.entity.Saddleable;
import net.minecraft.world.entity.animal.PolarBear;
import net.minecraft.world.entity.animal.horse.AbstractHorse;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.entity.living.LivingEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

import java.util.List;

/** Animals breed on their own (vanilla love mode, no player food) and die of old age. Config: config/zaialife.txt */
@Mod("zaialife")
public class ZaiaLife {
    static final String AGE = "zaialifeAge", SPAN = "zaialifeSpan", OWNER = "zaiaOwner"; // OWNER = Pokeball ally, has its own life system

    public ZaiaLife() {
        Cfg.load();
        MinecraftForge.EVENT_BUS.register(this);
    }

    /** pets, named animals, leashed animals and Pokeball allies never age and never auto-breed */
    static boolean protectedAnimal(Animal a) {
        if (a.hasCustomName() || a.isLeashed()) return true;
        // wolves/cats/parrots and horses/donkeys/llamas cannot breed wild in vanilla, polar bears have no breed goal: leave them alone
        if (a instanceof TamableAnimal || a instanceof AbstractHorse || a instanceof PolarBear) return true;
        if (a.isVehicle() || (a instanceof Saddleable s && s.isSaddled())) return true;
        return a.getPersistentData().hasUUID(OWNER);
    }

    @SubscribeEvent
    public void onTick(LivingEvent.LivingTickEvent e) {
        if (!(e.getEntity() instanceof Animal a) || a.level().isClientSide) return;
        if ((a.tickCount + a.getId()) % 20 != 0) return; // once a second, spread over ticks
        if (protectedAnimal(a)) return;
        if (Cfg.AGING) aging(a);
        if (a.isAlive() && Cfg.BREEDING) breeding(a);
    }

    private void aging(Animal a) {
        CompoundTag d = a.getPersistentData();
        if (!d.contains(SPAN)) {
            int span = (int) ((Cfg.LIFE_MIN + a.getRandom().nextDouble() * (Cfg.LIFE_MAX - Cfg.LIFE_MIN)) * 60);
            d.putInt(SPAN, span);
            // babies start at 0; adults that already existed get a random head start so they do not all die together
            d.putInt(AGE, a.isBaby() ? 0 : (int) (a.getRandom().nextDouble() * 0.6 * span));
        }
        int age = d.getInt(AGE) + 1;
        d.putInt(AGE, age);
        if (age >= d.getInt(SPAN)) {
            if (Cfg.DEATH_DROPS) a.hurt(a.damageSources().genericKill(), Float.MAX_VALUE);
            else a.discard();
        }
    }

    private void breeding(Animal a) {
        if (a.tickCount % (Cfg.BREED_SECONDS * 20) >= 20) return; // one try per BREED_SECONDS (the 1 s window is hit once)
        if (a.getAge() != 0 || a.isInLove() || !a.canFallInLove()) return;
        if (a.getRandom().nextDouble() >= Cfg.BREED_CHANCE) return;
        double r = Cfg.MATE_RANGE;
        List<? extends Animal> mates = a.level().getEntitiesOfClass(a.getClass(), a.getBoundingBox().inflate(r),
                m -> m != a && m.getType() == a.getType() && m.isAlive() && m.getAge() == 0 && !m.isInLove() && m.canFallInLove() && !protectedAnimal(m));
        if (mates.isEmpty()) return;
        double c = 32;
        int crowd = a.level().getEntitiesOfClass(a.getClass(), a.getBoundingBox().inflate(c), m -> m.getType() == a.getType() && m.isAlive()).size();
        if (crowd >= Cfg.AREA_CAP) return;
        Animal mate = mates.get(a.getRandom().nextInt(mates.size()));
        a.setInLove(null);
        mate.setInLove(null);
    }
}

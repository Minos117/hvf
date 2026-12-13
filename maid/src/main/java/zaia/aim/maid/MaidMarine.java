package zaia.aim.maid;

import com.github.tartaricacid.touhoulittlemaid.api.event.MaidTickEvent;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import java.util.UUID;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/** Space-marine toughness: maids on a ZAIA combat task get extra health, armor, damage and knockback resistance. */
public class MaidMarine {
    private static final UUID ID = UUID.fromString("5a1a0000-0000-4000-8000-00000000a001");

    @SubscribeEvent
    public void onTick(MaidTickEvent e) {
        EntityMaid m = e.getMaid();
        if (m.level().isClientSide() || m.tickCount % 20 != 0) return;
        var uid = m.getTask().getUid();
        String p = uid.getPath();
        boolean on = uid.getNamespace().equals("zaiaaim")
                && (p.equals("gun") || p.equals("melee") || p.equals("guard") || p.equals("all"));
        apply(m, Attributes.MAX_HEALTH, 20, on);
        apply(m, Attributes.ARMOR, 10, on);
        apply(m, Attributes.ATTACK_DAMAGE, 4, on);
        apply(m, Attributes.KNOCKBACK_RESISTANCE, 0.6, on);
        if (on && m.getHealth() > m.getMaxHealth()) m.setHealth(m.getMaxHealth());
    }

    private static void apply(EntityMaid m, Attribute a, double v, boolean on) {
        AttributeInstance i = m.getAttribute(a);
        if (i == null) return;
        boolean has = i.getModifier(ID) != null;
        if (on && !has) i.addTransientModifier(new AttributeModifier(ID, "zaia_marine", v, AttributeModifier.Operation.ADDITION));
        else if (!on && has) i.removeModifier(ID);
    }
}

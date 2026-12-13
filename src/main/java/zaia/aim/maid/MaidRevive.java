package zaia.aim.maid;

import com.github.tartaricacid.touhoulittlemaid.api.event.MaidTickEvent;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraftforge.event.entity.EntityJoinLevelEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

/**
 * Wake-up fix: a maid that was put back down (or whose task was just changed) sometimes sits in idle
 * until something forces her brain to rebuild. Rebuild it ourselves shortly after she joins the world
 * and shortly after her task changes.
 */
public class MaidRevive {
    private static final String REFRESH = "zaia_refresh";
    private static final String TASK = "zaia_task";

    @SubscribeEvent
    public void onJoin(EntityJoinLevelEvent e) {
        if (!e.getLevel().isClientSide() && e.getEntity() instanceof EntityMaid m) {
            m.getPersistentData().putInt(REFRESH, 30);
        }
    }

    @SubscribeEvent
    public void onTick(MaidTickEvent e) {
        EntityMaid m = e.getMaid();
        if (!(m.level() instanceof ServerLevel sl)) return;
        CompoundTag t = m.getPersistentData();
        String uid = m.getTask().getUid().toString();
        String last = t.getString(TASK);
        if (!uid.equals(last)) {
            t.putString(TASK, uid);
            if (!last.isEmpty()) t.putInt(REFRESH, 10);
        }
        int c = t.getInt(REFRESH);
        if (c > 0) {
            t.putInt(REFRESH, c - 1);
            if (c == 1) m.refreshBrain(sl);
        }
    }
}

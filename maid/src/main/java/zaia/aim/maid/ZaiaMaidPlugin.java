package zaia.aim.maid;

import com.github.tartaricacid.touhoulittlemaid.api.ILittleMaid;
import com.github.tartaricacid.touhoulittlemaid.api.LittleMaidExtension;
import com.github.tartaricacid.touhoulittlemaid.entity.task.TaskManager;
import net.minecraft.world.item.Items;

/** Loaded only when Touhou Little Maid is installed (TLM scans for @LittleMaidExtension). */
@LittleMaidExtension
public class ZaiaMaidPlugin implements ILittleMaid {
    public ZaiaMaidPlugin() {
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new MaidRevive());
        net.minecraftforge.common.MinecraftForge.EVENT_BUS.register(new MaidMarine());
    }

    @Override
    public void addMaidTask(TaskManager manager) {
        manager.add(new ZCombatTask(ZCombatTask.Kind.ALL, "all", Items.NETHER_STAR));
        manager.add(new ZCombatTask(ZCombatTask.Kind.GUN, "gun", Items.CROSSBOW));
        manager.add(new ZCombatTask(ZCombatTask.Kind.MELEE, "melee", Items.IRON_SWORD));
        manager.add(new ZCombatTask(ZCombatTask.Kind.GUARD, "guard", Items.SHIELD));
        manager.add(new ZCombatTask(ZCombatTask.Kind.HUNT, "hunt", Items.COOKED_BEEF));
        manager.add(new ZWorkTask(ZWork.Mode.LUMBER, "lumberjack", Items.IRON_AXE));
        manager.add(new ZWorkTask(ZWork.Mode.MINE, "miner", Items.IRON_PICKAXE));
    }
}

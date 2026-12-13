package zaia.aim.maid;

import com.github.tartaricacid.touhoulittlemaid.api.task.IMaidTask;
import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.google.common.collect.Lists;
import com.mojang.datafixers.util.Pair;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.ai.behavior.BehaviorControl;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;

import java.util.List;

/** Lumberjack and miner. Uses an axe / pickaxe from the maid's own inventory. */
public class ZWorkTask implements IMaidTask {
    private final boolean lumber;
    private final ResourceLocation uid;
    private final Item icon;

    public ZWorkTask(boolean lumber, String path, Item icon) {
        this.lumber = lumber;
        this.uid = new ResourceLocation("zaiaaim", path);
        this.icon = icon;
    }

    @Override public ResourceLocation getUid() { return uid; }
    @Override public ItemStack getIcon() { return new ItemStack(icon); }
    @Override public SoundEvent getAmbientSound(EntityMaid maid) { return SoundEvents.VILLAGER_WORK_TOOLSMITH; }

    @Override
    public List<Pair<Integer, BehaviorControl<? super EntityMaid>>> createBrainTasks(EntityMaid maid) {
        return Lists.newArrayList(Pair.of(5, new ZWork(lumber)), Pair.of(6, new ZCollect()));
    }
}

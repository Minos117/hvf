package zaia.aim.maid;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.google.common.collect.ImmutableMap;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.Vec3;
import net.minecraftforge.common.Tags;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/** Lumberjack / miner behaviour: finds a tree or exposed ore, walks to it, equips the best tool she carries and breaks it. */
public class ZWork extends Behavior<EntityMaid> {
    private static final int RADIUS = 14;

    private final boolean lumber;
    private BlockPos target;
    private int progress, need, stuck, scanCd;
    private final Set<Long> bad = new HashSet<>();

    public ZWork(boolean lumber) {
        super(ImmutableMap.of(MemoryModuleType.ATTACK_TARGET, MemoryStatus.VALUE_ABSENT), 1200);
        this.lumber = lumber;
    }

    private boolean kind(ItemStack s) {
        return lumber ? s.getItem() instanceof AxeItem : s.getItem() instanceof PickaxeItem;
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, EntityMaid m) {
        if (m.isMaidInSittingPose()) return false;
        if (!MaidUtil.has(m, this::kind)) return false;
        if (target != null && valid(level, target)) return true;
        if (scanCd > 0) { scanCd--; return false; }
        scanCd = 40;
        target = find(level, m);
        reset();
        return target != null;
    }

    @Override
    protected boolean canStillUse(ServerLevel level, EntityMaid m, long time) {
        return target != null && !m.isMaidInSittingPose();
    }

    private void reset() { progress = 0; need = 0; stuck = 0; }

    private boolean valid(ServerLevel level, BlockPos p) {
        BlockState st = level.getBlockState(p);
        return lumber ? st.is(BlockTags.LOGS) : st.is(Tags.Blocks.ORES);
    }

    private BlockPos find(ServerLevel level, EntityMaid m) {
        List<BlockPos> cand = new ArrayList<>();
        BlockPos c = m.blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-RADIUS, -5, -RADIUS), c.offset(RADIUS, 8, RADIUS))) {
            if (bad.contains(p.asLong()) || !valid(level, p)) continue;
            if (!lumber && !oreOk(level, p)) continue;
            cand.add(p.immutable());
        }
        cand.sort((a, b) -> Double.compare(a.distSqr(c), b.distSqr(c)));
        int tested = 0;
        for (BlockPos p : cand) {
            if (++tested > 12) break;
            if (lumber && cluster(level, p).isEmpty()) { bad.add(p.asLong()); continue; }
            if (m.blockPosition().distSqr(p) > 20 && m.getNavigation().createPath(p, 2) == null) { bad.add(p.asLong()); continue; }
            return p;
        }
        return null;
    }

    /** Ore must touch open space (so she can reach it) and must not touch lava. */
    private boolean oreOk(ServerLevel level, BlockPos p) {
        boolean open = false;
        for (Direction d : Direction.values()) {
            BlockPos n = p.relative(d);
            BlockState s = level.getBlockState(n);
            if (level.getFluidState(n).is(FluidTags.LAVA)) return false;
            if (s.getCollisionShape(level, n).isEmpty() && level.getFluidState(n).isEmpty()) open = true;
        }
        return open;
    }

    /** Connected logs of a real tree (must touch leaves), so she does not tear down log houses. */
    private List<BlockPos> cluster(ServerLevel level, BlockPos start) {
        List<BlockPos> out = new ArrayList<>();
        Set<Long> seen = new HashSet<>();
        ArrayDeque<BlockPos> q = new ArrayDeque<>();
        q.add(start); seen.add(start.asLong());
        boolean leaves = false;
        while (!q.isEmpty() && out.size() < 128) {
            BlockPos p = q.poll();
            out.add(p);
            for (int dx = -1; dx <= 1; dx++) for (int dy = -1; dy <= 1; dy++) for (int dz = -1; dz <= 1; dz++) {
                if (dx == 0 && dy == 0 && dz == 0) continue;
                BlockPos n = p.offset(dx, dy, dz);
                BlockState s = level.getBlockState(n);
                if (s.is(BlockTags.LEAVES)) leaves = true;
                else if (s.is(BlockTags.LOGS) && seen.add(n.asLong())) q.add(n);
            }
        }
        return leaves ? out : List.of();
    }

    @Override
    protected void tick(ServerLevel level, EntityMaid m, long time) {
        if (target == null) return;
        if (!valid(level, target)) { target = null; return; }
        Vec3 c = Vec3.atCenterOf(target);
        if (m.getEyePosition().distanceTo(c) > 4.2) {
            BehaviorUtils.setWalkAndLookTargetMemories(m, target, 0.75f, 2);
            progress = 0;
            if (++stuck > 400) { bad.add(target.asLong()); target = null; }
            return;
        }
        stuck = 0;
        m.getNavigation().stop();
        m.getLookControl().setLookAt(c);
        BlockState st = level.getBlockState(target);
        if (!MaidUtil.holdBestTool(m, st, this::kind)) { bad.add(target.asLong()); target = null; return; }
        ItemStack tool = m.getMainHandItem();
        if (need == 0) {
            float hard = Math.max(0.2f, st.getDestroySpeed(level, target));
            float speed = Math.max(1f, tool.getDestroySpeed(st));
            need = (int) Math.max(6, hard * 30f / speed);
        }
        if (++progress % 6 == 0) m.swing(InteractionHand.MAIN_HAND);
        if (progress < need) return;

        List<BlockPos> blocks = lumber ? cluster(level, target) : List.of(target);
        if (blocks.isEmpty()) blocks = List.of(target);
        for (BlockPos p : blocks) {
            BlockState s = level.getBlockState(p);
            for (ItemStack drop : Block.getDrops(s, level, p, level.getBlockEntity(p), m, tool)) Block.popResource(level, p, drop);
            level.destroyBlock(p, false, m);
        }
        tool.hurtAndBreak(Math.max(1, blocks.size() / 3), m, e -> e.broadcastBreakEvent(InteractionHand.MAIN_HAND));
        target = null;
        scanCd = 0;
        reset();
    }

    @Override
    protected void stop(ServerLevel level, EntityMaid m, long time) {
        target = null;
        reset();
    }
}

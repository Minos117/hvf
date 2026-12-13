package zaia.aim.maid;

import com.github.tartaricacid.touhoulittlemaid.entity.passive.EntityMaid;
import com.google.common.collect.ImmutableMap;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.tags.BlockTags;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.ai.behavior.Behavior;
import net.minecraft.world.entity.ai.behavior.BehaviorUtils;
import net.minecraft.world.entity.ai.memory.MemoryModuleType;
import net.minecraft.world.entity.ai.memory.MemoryStatus;
import net.minecraft.world.item.AxeItem;
import net.minecraft.world.item.DiggerItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.PickaxeItem;
import net.minecraft.world.level.ClipContext;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.BlockHitResult;
import net.minecraft.world.phys.HitResult;
import net.minecraft.world.phys.Vec3;
import net.minecraft.core.Direction;
import net.minecraftforge.common.Tags;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Lumberjack / miner behaviour. Finds a tree or ore, walks to it, equips the best tool she carries and breaks it.
 * If something is in the way (leaves, dirt, stone) she breaks that first, so she can reach trunks inside leaves and buried ore.
 */
public class ZWork extends Behavior<EntityMaid> {
    public enum Mode { LUMBER, MINE, BOTH }

    private static final int RADIUS = 14;
    static final String KEY = "zaia_work_until";

    private final Mode mode;
    private BlockPos target;     // the log / ore we want
    private BlockPos cur;        // the block being broken right now (target or something blocking it)
    private int progress, need, stuck, scanCd;
    private final Set<Long> bad = new HashSet<>();

    public ZWork(Mode mode) {
        super(ImmutableMap.of(MemoryModuleType.ATTACK_TARGET, MemoryStatus.VALUE_ABSENT), 1200);
        this.mode = mode;
    }

    private static boolean axe(ItemStack s) { return s.getItem() instanceof AxeItem; }
    private static boolean pick(ItemStack s) { return s.getItem() instanceof PickaxeItem; }
    private static boolean anyTool(ItemStack s) { return s.getItem() instanceof DiggerItem; }

    private boolean isLog(BlockState st) { return mode != Mode.MINE && st.is(BlockTags.LOGS); }
    private boolean isOre(BlockState st) { return mode != Mode.LUMBER && st.is(Tags.Blocks.ORES); }

    private boolean valid(ServerLevel level, BlockPos p) {
        BlockState st = level.getBlockState(p);
        return isLog(st) || isOre(st);
    }

    @Override
    protected boolean checkExtraStartConditions(ServerLevel level, EntityMaid m) {
        if (m.isMaidInSittingPose()) return false;
        if (m.getPersistentData().getLong(ZCollect.KEY) > level.getGameTime()) return false;
        boolean canLog = mode != Mode.MINE && MaidUtil.has(m, ZWork::axe);
        boolean canOre = mode != Mode.LUMBER && MaidUtil.has(m, ZWork::pick);
        if (!canLog && !canOre) return false;
        if (target != null && valid(level, target)) return true;
        if (scanCd > 0) { scanCd--; return false; }
        scanCd = 40;
        target = find(level, m, canLog, canOre);
        cur = null;
        reset();
        return target != null;
    }

    @Override
    protected boolean canStillUse(ServerLevel level, EntityMaid m, long time) {
        return target != null && !m.isMaidInSittingPose();
    }

    private void reset() { progress = 0; need = 0; }

    private BlockPos find(ServerLevel level, EntityMaid m, boolean canLog, boolean canOre) {
        List<BlockPos> cand = new ArrayList<>();
        BlockPos c = m.blockPosition();
        for (BlockPos p : BlockPos.betweenClosed(c.offset(-RADIUS, -6, -RADIUS), c.offset(RADIUS, 10, RADIUS))) {
            if (bad.contains(p.asLong())) continue;
            BlockState st = level.getBlockState(p);
            if (canLog && isLog(st)) { cand.add(p.immutable()); continue; }
            if (canOre && isOre(st) && !touchesLava(level, p)) cand.add(p.immutable());
        }
        cand.sort((a, b) -> Double.compare(a.distSqr(c), b.distSqr(c)));
        int tested = 0;
        for (BlockPos p : cand) {
            if (++tested > 12) break;
            if (isLog(level.getBlockState(p)) && cluster(level, p).isEmpty()) { bad.add(p.asLong()); continue; }
            return p;
        }
        return null;
    }

    private static boolean touchesLava(ServerLevel level, BlockPos p) {
        for (Direction d : Direction.values()) if (level.getFluidState(p.relative(d)).is(FluidTags.LAVA)) return true;
        return false;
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

    /** A block she may dig through when it blocks the way. */
    private static boolean diggable(ServerLevel level, BlockPos p, BlockState st) {
        if (st.isAir() || !st.getFluidState().isEmpty()) return false;
        float h = st.getDestroySpeed(level, p);
        if (h < 0 || h > 8) return false;                 // bedrock, obsidian...
        if (level.getBlockEntity(p) != null) return false; // chests, spawners...
        return !touchesLava(level, p);
    }

    @Override
    protected void tick(ServerLevel level, EntityMaid m, long time) {
        m.getPersistentData().putLong(KEY, time + 10);
        if (target == null) return;
        if (!valid(level, target)) { target = null; cur = null; reset(); return; }
        Vec3 c = Vec3.atCenterOf(target);
        Vec3 eye = m.getEyePosition();
        double dist = eye.distanceTo(c);

        if (dist > 4.2 && stuck < 40) {
            BehaviorUtils.setWalkAndLookTargetMemories(m, target, 0.75f, 2);
            stuck++;
            cur = null;
            reset();
            return;
        }
        if (stuck >= 40 && dist > 12 && ++stuck > 400) { bad.add(target.asLong()); target = null; return; }

        // reachable now: what stands between us and the target?
        Vec3 aim = dist > 4.2 ? eye.add(c.subtract(eye).normalize().scale(4.2)) : c;
        BlockHitResult hit = level.clip(new ClipContext(eye, aim, ClipContext.Block.COLLIDER, ClipContext.Fluid.NONE, m));
        BlockPos want = target;
        if (hit.getType() == HitResult.Type.BLOCK && !hit.getBlockPos().equals(target)) {
            BlockPos ob = hit.getBlockPos();
            if (!diggable(level, ob, level.getBlockState(ob))) { bad.add(target.asLong()); target = null; cur = null; return; }
            want = ob;
        } else if (dist > 4.2) { // path is clear but too far: keep walking
            BehaviorUtils.setWalkAndLookTargetMemories(m, target, 0.75f, 2);
            stuck = 0;
            return;
        }
        if (!want.equals(cur)) { cur = want; reset(); }

        m.getNavigation().stop();
        m.getLookControl().setLookAt(Vec3.atCenterOf(cur));
        BlockState st = level.getBlockState(cur);
        boolean mainTarget = cur.equals(target);
        boolean ok = isLog(st) ? MaidUtil.holdBestTool(m, st, ZWork::axe)
                : isOre(st) ? MaidUtil.holdBestTool(m, st, ZWork::pick)
                : MaidUtil.holdBestTool(m, st, ZWork::anyTool) || !st.requiresCorrectToolForDrops();
        if (!ok) { bad.add(target.asLong()); target = null; cur = null; return; }
        ItemStack tool = m.getMainHandItem();
        if (need == 0) {
            float hard = Math.max(0.2f, st.getDestroySpeed(level, cur));
            float speed = Math.max(1f, tool.getDestroySpeed(st));
            need = (int) Math.max(5, hard * 30f / speed);
        }
        if (++progress % 6 == 0) m.swing(InteractionHand.MAIN_HAND);
        if (progress < need) return;

        List<BlockPos> blocks = (mainTarget && isLog(st)) ? cluster(level, cur) : List.of(cur);
        if (blocks.isEmpty()) blocks = List.of(cur);
        for (BlockPos p : blocks) {
            BlockState s = level.getBlockState(p);
            for (ItemStack drop : Block.getDrops(s, level, p, level.getBlockEntity(p), m, tool)) Block.popResource(level, p, drop);
            level.destroyBlock(p, false, m);
        }
        if (tool.isDamageableItem()) tool.hurtAndBreak(Math.max(1, blocks.size() / 3), m, e -> e.broadcastBreakEvent(InteractionHand.MAIN_HAND));
        if (mainTarget) { target = null; scanCd = 0; }
        cur = null;
        reset();
        stuck = 0;
    }

    @Override
    protected void stop(ServerLevel level, EntityMaid m, long time) {
        target = null;
        cur = null;
        reset();
        stuck = 0;
        m.getPersistentData().putLong(KEY, 0);
    }
}

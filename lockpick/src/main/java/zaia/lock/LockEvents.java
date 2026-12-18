package zaia.lock;

import net.minecraft.core.BlockPos;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = "zaialock")
public final class LockEvents {
    @SubscribeEvent(priority = EventPriority.HIGH)
    public static void click(PlayerInteractEvent.RightClickBlock e) {
        Level l = e.getLevel();
        BlockState bs = l.getBlockState(e.getPos());
        if (bs.getBlock() instanceof net.minecraft.world.level.block.DoorBlock) { door(e, l, bs); return; }
        BlockEntity be = l.getBlockEntity(e.getPos());
        if (be == null || !(be instanceof net.minecraft.world.Container)) return;
        if (!(be instanceof net.minecraft.world.level.block.entity.RandomizableContainerBlockEntity)) return;
        Player p = e.getEntity();
        ItemStack held = e.getItemStack();
        boolean lockItem = held.getItem() instanceof LockItem;
        // roll a lock on a natural loot container the first time somebody touches it
        if (!l.isClientSide && !Locks.rolled(be) && Locks.hasLootTable(be)) {
            int lvl = 0;
            if (l.random.nextDouble() < LockConfig.CHANCE.get()) lvl = 1 + l.random.nextInt(LockConfig.MAX_LEVEL.get());
            Locks.apply(l, e.getPos(), lvl, false);
        }
        if (lockItem && !p.isSecondaryUseActive() && !(l.isClientSide ? false : Locks.isLocked(be))) {
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.sidedSuccess(l.isClientSide));
            if (!l.isClientSide && Locks.level(be) == 0) {
                Locks.apply(l, e.getPos(), ((LockItem) held.getItem()).level, false);
                if (!p.getAbilities().instabuild) held.shrink(1);
                l.playSound(null, e.getPos(), SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1f, 1.2f);
                p.displayClientMessage(Component.translatable("msg.zaialock.locked_now", Component.translatable("lock.zaialock.l" + ((LockItem) held.getItem()).level)), true);
            }
            return;
        }
        if (l.isClientSide || !Locks.isLocked(be)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        int lvl = Locks.level(be);
        if (held.getItem() instanceof PickItem && p instanceof ServerPlayer sp) {
            int picks = count(p);
            LockNet.toClient(sp, new LockNet.Open(e.getPos(), lvl, l.random.nextFloat() * 180f, picks));
        } else {
            p.displayClientMessage(Component.translatable("msg.zaialock.locked", Component.translatable("lock.zaialock.l" + lvl)), true);
            l.playSound(null, e.getPos(), SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 1f, 1f);
        }
    }

    private static void door(PlayerInteractEvent.RightClickBlock e, Level l, BlockState bs) {
        if (!(l instanceof net.minecraft.server.level.ServerLevel sl)) return;
        Player p = e.getEntity();
        ItemStack held = e.getItemStack();
        BlockPos pos = DoorLocks.low(bs, e.getPos());
        DoorLocks dl = DoorLocks.get(sl);
        if (held.getItem() instanceof LockItem li && !p.isSecondaryUseActive() && dl.level(pos) == 0) {
            dl.set(pos, li.level, false);
            if (!p.getAbilities().instabuild) held.shrink(1);
            sl.playSound(null, pos, SoundEvents.IRON_TRAPDOOR_CLOSE, SoundSource.BLOCKS, 1f, 1.2f);
            p.displayClientMessage(Component.translatable("msg.zaialock.locked_now", Component.translatable("lock.zaialock.l" + li.level)), true);
            e.setCanceled(true);
            e.setCancellationResult(InteractionResult.SUCCESS);
            return;
        }
        if (!dl.isLocked(pos)) return;
        e.setCanceled(true);
        e.setCancellationResult(InteractionResult.SUCCESS);
        int lvl = dl.level(pos);
        if (held.getItem() instanceof PickItem && p instanceof ServerPlayer sp) {
            LockNet.toClient(sp, new LockNet.Open(pos, lvl, l.random.nextFloat() * 180f, count(p)));
        } else {
            p.displayClientMessage(Component.translatable("msg.zaialock.locked", Component.translatable("lock.zaialock.l" + lvl)), true);
            l.playSound(null, pos, SoundEvents.CHEST_LOCKED, SoundSource.BLOCKS, 1f, 1f);
        }
    }

    static int count(Player p) {
        int n = 0;
        for (ItemStack s : p.getInventory().items) if (s.getItem() instanceof PickItem) n += s.getCount();
        return n;
    }

    static void result(ServerPlayer p, LockNet.Result m) {
        Level l = p.level();
        if (p.distanceToSqr(m.pos().getX() + .5, m.pos().getY() + .5, m.pos().getZ() + .5) > 64) return;
        BlockState ds = l.getBlockState(m.pos());
        boolean isDoor = ds.getBlock() instanceof net.minecraft.world.level.block.DoorBlock;
        DoorLocks dl = isDoor && l instanceof net.minecraft.server.level.ServerLevel sl ? DoorLocks.get(sl) : null;
        BlockPos dp = DoorLocks.low(ds, m.pos());
        BlockEntity be = l.getBlockEntity(m.pos());
        if (isDoor ? (dl == null || !dl.isLocked(dp)) : (be == null || !Locks.isLocked(be))) return;
        int left = Math.min(m.broken(), count(p));
        if (!p.getAbilities().instabuild) {
            for (ItemStack s : p.getInventory().items) {
                if (left <= 0) break;
                if (s.getItem() instanceof PickItem) { int t = Math.min(left, s.getCount()); s.shrink(t); left -= t; }
            }
        }
        if (!m.ok()) return;
        if (count(p) <= 0 && !p.getAbilities().instabuild && m.broken() <= 0) return; // no picks: cannot have succeeded
        if (isDoor) {
            dl.set(dp, dl.level(dp), true);
            l.playSound(null, m.pos(), SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1f, 1.4f);
            ((net.minecraft.world.level.block.DoorBlock) ds.getBlock()).setOpen(p, l, l.getBlockState(dp), dp, true);
            return;
        }
        Locks.apply(l, m.pos(), Locks.level(be), true);
        l.playSound(null, m.pos(), SoundEvents.IRON_DOOR_OPEN, SoundSource.BLOCKS, 1f, 1.4f);
        BlockState s = l.getBlockState(m.pos());
        var prov = s.getMenuProvider(l, m.pos());
        if (prov != null) p.openMenu(prov);
    }

    private LockEvents() { }
}

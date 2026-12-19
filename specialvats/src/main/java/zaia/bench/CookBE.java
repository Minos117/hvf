package zaia.bench;

import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.Tag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.Containers;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.crafting.RecipeType;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraftforge.common.ForgeHooks;
import net.minecraftforge.items.IItemHandler;
import net.minecraftforge.items.ItemHandlerHelper;

/** Auto cooking: burns fuel from its slot, pulls raw food out of the chests around, cooks it and puts it back into the same chest. Lives on the origin part only. */
public class CookBE extends BlockEntity {
    final SimpleContainer fuel = new SimpleContainer(1);
    /** ghost slots: items listed here are never pulled */
    final SimpleContainer black = new SimpleContainer(9);
    int pool, poolMax, cd;
    /** the raw item on the grill, what it turns into, ticks left / total, and which chest it came from */
    ItemStack cur = ItemStack.EMPTY, out = ItemStack.EMPTY;
    int prog, total;
    long src = Long.MIN_VALUE;
    /** client only: game time the current item started cooking */
    long clientStart;

    public CookBE(BlockPos pos, BlockState state) {
        super(Bench.COOK_BE.get(), pos, state);
        fuel.addListener(c -> setChanged());
        black.addListener(c -> setChanged());
    }

    @Override protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.put("Fuel", fuel.createTag());
        t.put("Black", black.createTag());
        t.putInt("Pool", pool);
        t.putInt("PoolMax", poolMax);
        t.put("Cur", cur.save(new CompoundTag()));
        t.put("Out", out.save(new CompoundTag()));
        t.putInt("Prog", prog);
        t.putInt("Total", total);
        t.putLong("Src", src);
    }

    @Override public void load(CompoundTag t) {
        super.load(t);
        fuel.fromTag(t.getList("Fuel", Tag.TAG_COMPOUND));
        black.fromTag(t.getList("Black", Tag.TAG_COMPOUND));
        pool = t.getInt("Pool");
        poolMax = t.getInt("PoolMax");
        cur = ItemStack.of(t.getCompound("Cur"));
        out = ItemStack.of(t.getCompound("Out"));
        prog = t.getInt("Prog");
        total = t.getInt("Total");
        src = t.contains("Src") ? t.getLong("Src") : Long.MIN_VALUE;
    }

    // ---- client sync (the renderer shows the item on the grill) ----
    @Override public CompoundTag getUpdateTag() { CompoundTag t = new CompoundTag(); saveAdditional(t); return t; }
    @Override public net.minecraft.network.protocol.Packet<net.minecraft.network.protocol.game.ClientGamePacketListener> getUpdatePacket() { return net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket.create(this); }
    @Override public void handleUpdateTag(CompoundTag t) { load(t); stamp(); }
    @Override public void onDataPacket(net.minecraft.network.Connection c, net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket pkt) { super.onDataPacket(c, pkt); stamp(); }
    private void stamp() { if (level != null) clientStart = level.getGameTime() - (total - prog); }
    private void sync() { setChanged(); if (level != null) level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3); }

    @Override public net.minecraft.world.phys.AABB getRenderBoundingBox() { return new net.minecraft.world.phys.AABB(worldPosition).inflate(2); }

    void dropContents() {
        if (level == null) return;
        Containers.dropContents(level, worldPosition, fuel);
        if (!cur.isEmpty()) Containers.dropItemStack(level, worldPosition.getX() + .5, worldPosition.getY() + 1, worldPosition.getZ() + .5, cur);
    }

    private boolean blacklisted(ItemStack s) {
        for (int i = 0; i < black.getContainerSize(); i++) {
            ItemStack b = black.getItem(i);
            if (!b.isEmpty() && ItemStack.isSameItem(b, s)) return true;
        }
        return false;
    }

    private boolean refuel() {
        ItemStack f = fuel.getItem(0);
        int burn = f.isEmpty() ? 0 : ForgeHooks.getBurnTime(f, RecipeType.SMELTING);
        if (burn <= 0) return false;
        ItemStack rem = f.getCraftingRemainingItem();
        if (f.getCount() <= 1) fuel.setItem(0, rem); else { f.shrink(1); fuel.setChanged(); }
        pool += burn;
        poolMax = burn;
        setChanged();
        return true;
    }

    private static ItemStack cooked(Level l, ItemStack raw) {
        var c = new SimpleContainer(raw.copyWithCount(1));
        var r = l.getRecipeManager().getRecipeFor(RecipeType.SMOKING, c, l);
        if (r.isPresent()) return r.get().assemble(c, l.registryAccess());
        var s = l.getRecipeManager().getRecipeFor(RecipeType.SMELTING, c, l);
        if (s.isPresent()) { ItemStack out = s.get().assemble(c, l.registryAccess()); if (out.isEdible()) return out; }
        return ItemStack.EMPTY;
    }

    private void finish(ServerLevel sl, BlockPos p, Storage st) {
        ItemStack rest = out.copy();
        for (int k = 0; k < st.handlers().size() && !rest.isEmpty(); k++) {
            if (st.posOf(k).asLong() != src) continue;
            rest = ItemHandlerHelper.insertItem(st.handlers().get(k), rest, false);
        }
        for (IItemHandler h : st.handlers()) { if (rest.isEmpty()) break; rest = ItemHandlerHelper.insertItem(h, rest, false); }
        if (!rest.isEmpty()) Containers.dropItemStack(sl, p.getX() + .5, p.getY() + 1.7, p.getZ() + .5, rest); // never lose food
        cur = ItemStack.EMPTY; out = ItemStack.EMPTY; prog = 0; total = 0; src = Long.MIN_VALUE; cd = 1;
        sl.playSound(null, p, SoundEvents.SMOKER_SMOKE, SoundSource.BLOCKS, 0.6f, 1f);
        sync();
    }

    static void tick(Level l, BlockPos p, BlockState s, CookBE be) {
        if (!(l instanceof ServerLevel sl)) return;
        if (!be.cur.isEmpty()) { // an item is on the grill
            if (be.prog % 8 == 0) sl.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE, p.getX() + 1.0, p.getY() + 1.75, p.getZ() + .5, 1, .2, .02, .2, .005);
            if (--be.prog > 0) return;
            be.finish(sl, p, Storage.scan(sl, p, s.getValue(BenchBlock.FACING)));
            return;
        }
        if (--be.cd > 0) return;
        int cost = BenchConfig.COOK_COST.get();
        be.cd = 20;
        if (be.pool < cost && be.fuel.getItem(0).isEmpty()) { be.cd = 40; return; }
        Storage st = Storage.scan(sl, p, s.getValue(BenchBlock.FACING));
        for (int k = 0; k < st.handlers().size(); k++) {
            IItemHandler h = st.handlers().get(k);
            for (int i = 0; i < h.getSlots(); i++) {
                ItemStack raw = h.getStackInSlot(i);
                if (raw.isEmpty() || be.blacklisted(raw)) continue;
                ItemStack res = cooked(l, raw);
                if (res.isEmpty()) continue;
                // the result has to fit back into this same chest
                if (!ItemHandlerHelper.insertItem(h, res.copy(), true).isEmpty() && raw.getCount() > 1) continue;
                while (be.pool < cost && be.refuel()) { }
                if (be.pool < cost) { be.cd = 40; return; }
                ItemStack took = h.extractItem(i, 1, false);
                if (took.isEmpty()) continue;
                be.pool -= cost;
                be.cur = took; be.out = res; be.src = st.posOf(k).asLong();
                be.total = be.prog = Math.max(1, BenchConfig.COOK_INTERVAL.get());
                l.playSound(null, p, SoundEvents.SMOKER_SMOKE, SoundSource.BLOCKS, 0.8f, 1f);
                be.sync();
                return;
            }
        }
        be.cd = 60; // nothing to cook: look again in a few seconds
    }
}

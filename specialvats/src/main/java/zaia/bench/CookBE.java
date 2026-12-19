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
    }

    @Override public void load(CompoundTag t) {
        super.load(t);
        fuel.fromTag(t.getList("Fuel", Tag.TAG_COMPOUND));
        black.fromTag(t.getList("Black", Tag.TAG_COMPOUND));
        pool = t.getInt("Pool");
        poolMax = t.getInt("PoolMax");
    }

    void dropContents() {
        if (level != null) Containers.dropContents(level, worldPosition, fuel);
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

    static void tick(Level l, BlockPos p, BlockState s, CookBE be) {
        if (!(l instanceof ServerLevel sl) || --be.cd > 0) return;
        int cost = BenchConfig.COOK_COST.get();
        be.cd = BenchConfig.COOK_INTERVAL.get();
        if (be.pool < cost && be.fuel.getItem(0).isEmpty()) { be.cd = 40; return; }
        Direction f = s.getValue(BenchBlock.FACING);
        Storage st = Storage.scan(sl, p, f);
        for (IItemHandler h : st.handlers()) {
            for (int i = 0; i < h.getSlots(); i++) {
                ItemStack raw = h.getStackInSlot(i);
                if (raw.isEmpty() || be.blacklisted(raw)) continue;
                ItemStack out = cooked(l, raw);
                if (out.isEmpty()) continue;
                // the result has to fit back into this same chest
                if (!ItemHandlerHelper.insertItem(h, out.copy(), true).isEmpty() && raw.getCount() > 1) continue;
                while (be.pool < cost && be.refuel()) { }
                if (be.pool < cost) { be.cd = 40; return; }
                ItemStack took = h.extractItem(i, 1, false);
                if (took.isEmpty()) continue;
                be.pool -= cost;
                be.setChanged();
                ItemStack rest = h.insertItem(i, out.copy(), false);
                if (!rest.isEmpty()) rest = ItemHandlerHelper.insertItem(h, rest, false);
                if (!rest.isEmpty()) { // should not happen; never lose food
                    Containers.dropItemStack(l, p.getX() + .5, p.getY() + 1.1, p.getZ() + .5, rest);
                }
                l.playSound(null, p, SoundEvents.SMOKER_SMOKE, SoundSource.BLOCKS, 0.6f, 1f);
                sl.sendParticles(net.minecraft.core.particles.ParticleTypes.SMOKE, p.getX() + .5, p.getY() + 1.2, p.getZ() + .5, 2, .15, .05, .15, .01);
                return;
            }
        }
        be.cd = 60; // nothing to cook: look again in a few seconds
    }
}

package zaia.bench;

import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.core.Direction;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.entity.ChestLidController;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

/** Both halves have a block entity; only the origin half (PART 0) holds items. The other half forwards the item-handler capability. */
public class VaultBE extends BlockEntity {
    final Vault vault = new Vault();
    private final LazyOptional<IItemHandler> handler = LazyOptional.of(() -> vault);
    final ChestLidController lid = new ChestLidController();
    int openers;
    int ver;

    public VaultBE(BlockPos pos, BlockState state) {
        super(Bench.VAULT_BE.get(), pos, state);
        vault.changed = () -> { ver++; setChanged(); };
    }

    boolean origin() { return getBlockState().getValue(VaultBlock.PART) == 0; }

    @NotNull
    @Override
    public <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        if (cap == ForgeCapabilities.ITEM_HANDLER) {
            if (origin()) return handler.cast();
            if (level != null) {
                BlockState s = getBlockState();
                BlockPos o = VaultBlock.origin(s, worldPosition);
                if (level.getBlockEntity(o) instanceof VaultBE v && v.origin()) return v.handler.cast();
            }
            return LazyOptional.empty();
        }
        return super.getCapability(cap, side);
    }

    @Override public void invalidateCaps() { super.invalidateCaps(); handler.invalidate(); }

    @Override protected void saveAdditional(CompoundTag t) { super.saveAdditional(t); if (origin()) t.put("Items", vault.save().get("Items")); }
    @Override public void load(CompoundTag t) { super.load(t); vault.load(t); }

    @Override public AABB getRenderBoundingBox() { return new AABB(worldPosition).inflate(1.5); }

    private void signal() {
        if (level != null) level.blockEvent(worldPosition, getBlockState().getBlock(), 1, openers);
    }

    void startOpen(Player p) {
        if (remove || p.isSpectator() || level == null) return;
        if (openers < 0) openers = 0;
        openers++;
        if (openers == 1) level.playSound(null, worldPosition.getX() + 1.0, worldPosition.getY() + 0.5, worldPosition.getZ() + 1.0, SoundEvents.CHEST_OPEN, SoundSource.BLOCKS, 0.5f, level.random.nextFloat() * 0.1f + 0.9f);
        signal();
    }

    void stopOpen(Player p) {
        if (remove || p.isSpectator() || level == null) return;
        openers--;
        if (openers <= 0) {
            openers = 0;
            level.playSound(null, worldPosition.getX() + 1.0, worldPosition.getY() + 0.5, worldPosition.getZ() + 1.0, SoundEvents.CHEST_CLOSE, SoundSource.BLOCKS, 0.5f, level.random.nextFloat() * 0.1f + 0.9f);
        }
        signal();
    }

    @Override
    public boolean triggerEvent(int id, int type) {
        if (id == 1) { lid.shouldBeOpen(type > 0); return true; }
        return super.triggerEvent(id, type);
    }

    static void tick(Level l, BlockPos p, BlockState s, VaultBE be) { be.lid.tickLid(); }
}

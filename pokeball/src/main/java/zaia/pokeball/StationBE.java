package zaia.pokeball;

import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Direction;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.network.protocol.Packet;
import net.minecraft.network.protocol.game.ClientGamePacketListener;
import net.minecraft.network.protocol.game.ClientboundBlockEntityDataPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.Containers;
import net.minecraft.world.MenuProvider;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.AbstractContainerMenu;
import net.minecraft.world.inventory.ContainerData;
import net.minecraft.world.item.BlockItem;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.Level;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.entity.BlockEntity;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.level.block.state.properties.IntegerProperty;
import net.minecraft.world.level.block.state.properties.Property;
import net.minecraft.world.phys.AABB;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ForgeCapabilities;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.items.IItemHandler;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

import java.util.ArrayList;
import java.util.List;

/**
 * A captured mob works here. Slots: 0 ball, 1 food, 2-4 upgrade chips, 5-7 settings (ore chip / seeds), 8-16 output.
 * Pipes pull from the output and may push food in.
 */
public class StationBE extends BlockEntity implements MenuProvider {
    public static final int BALL = 0, FOOD = 1, CHIP0 = 2, CFG0 = 5, OUT0 = 8, SIZE = 17;
    public static final int ST_OK = 0, ST_NOBALL = 1, ST_NOCFG = 2, ST_FULL = 3, ST_DEAD = 4;

    final SimpleContainer inv = new SimpleContainer(SIZE) { @Override public void setChanged() { super.setChanged(); StationBE.this.setChanged(); } };
    int choice, progress, total = 200, status = ST_NOBALL, seedIdx, look;
    boolean working;
    public long produced;
    private int syncHash;

    // client side only
    ItemStack clientBall = ItemStack.EMPTY;
    boolean clientWorking;
    Entity clientMob;
    int clientMobHash;
    boolean clientMobFailed;

    public StationBE(BlockPos p, BlockState s) { super(ZaiaPokeball.STATION_BE.get(), p, s); }

    public Kind kind() { return getBlockState().getBlock() instanceof StationBlock sb ? sb.kind : Kind.WOOD; }
    public int rot() { return getBlockState().hasProperty(StationBlock.ROT) ? getBlockState().getValue(StationBlock.ROT) : 0; }

    public static boolean isFullBall(ItemStack s) { return (s.is(ZaiaPokeball.FULL.get()) || s.is(ZaiaPokeball.MASTER_FULL.get())) && s.getTag() != null && s.getTag().contains("Mob"); }
    @Nullable public static CompoundTag mobTag(ItemStack s) { return isFullBall(s) ? s.getTag().getCompound("Mob") : null; }

    int chips(ChipItem.Type t) {
        int n = 0;
        for (int i = CHIP0; i < CHIP0 + 3; i++) if (inv.getItem(i).getItem() instanceof ChipItem c && c.type == t) n += Math.min(3, inv.getItem(i).getCount());
        return n;
    }

    /** the crop block of a seed item, fully grown, or null */
    @Nullable public static BlockState grownCrop(ItemStack seed) {
        if (!(seed.getItem() instanceof BlockItem bi)) return null;
        BlockState s = bi.getBlock().defaultBlockState();
        for (Property<?> p : s.getProperties())
            if (p.getName().equals("age") && p instanceof IntegerProperty ip) {
                int max = ip.getPossibleValues().stream().max(Integer::compare).orElse(0);
                return s.setValue(ip, max);
            }
        return null;
    }

    /** the main item this station makes right now, or EMPTY when nothing is set */
    ItemStack primary() {
        return switch (kind()) {
            case WOOD -> new ItemStack(Kind.LOGS[Math.floorMod(choice, Kind.LOGS.length)]);
            case STONE -> new ItemStack(Kind.STONES[Math.floorMod(choice, Kind.STONES.length)]);
            case ORE -> inv.getItem(CFG0).getItem() instanceof ChipItem c && c.type == ChipItem.Type.ORE ? new ItemStack(c.ore.get()) : ItemStack.EMPTY;
            case FARM -> {
                for (int i = 0; i < 3; i++) {
                    ItemStack s = inv.getItem(CFG0 + Math.floorMod(seedIdx + i, 3));
                    if (!s.isEmpty() && grownCrop(s) != null) yield s;
                }
                yield ItemStack.EMPTY;
            }
        };
    }

    int cycleTicks(CompoundTag mob) {
        double t = 200;
        if (kind() == Kind.ORE && inv.getItem(CFG0).getItem() instanceof ChipItem c) t *= c.oreSlow;
        t *= Math.pow(0.75, chips(ChipItem.Type.SPEED));
        t /= 1.0 + 0.05 * Ally.level(Ally.forgeData(mob));
        return Math.max(20, (int) t);
    }

    boolean room(ItemStack s) {
        for (int i = OUT0; i < SIZE; i++) {
            ItemStack o = inv.getItem(i);
            if (o.isEmpty() || (ItemStack.isSameItemSameTags(o, s) && o.getCount() < o.getMaxStackSize())) return true;
        }
        return false;
    }

    void put(ItemStack s) {
        for (int i = OUT0; i < SIZE && !s.isEmpty(); i++) {
            ItemStack o = inv.getItem(i);
            if (!o.isEmpty() && ItemStack.isSameItemSameTags(o, s) && o.getCount() < o.getMaxStackSize()) {
                int n = Math.min(s.getCount(), o.getMaxStackSize() - o.getCount()); o.grow(n); s.shrink(n);
            }
        }
        for (int i = OUT0; i < SIZE && !s.isEmpty(); i++) if (inv.getItem(i).isEmpty()) { inv.setItem(i, s.copy()); s.setCount(0); }
    }

    void produce(ServerLevel l, CompoundTag mob) {
        int n = 1 + chips(ChipItem.Type.YIELD) + (mob.getFloat("Health") >= 100 ? 1 : 0);
        var r = l.random;
        List<ItemStack> out = new ArrayList<>();
        switch (kind()) {
            case WOOD -> {
                int c = Math.floorMod(choice, Kind.LOGS.length);
                out.add(new ItemStack(Kind.LOGS[c], n));
                if (r.nextFloat() < 0.3f) out.add(new ItemStack(Items.STICK, 1 + r.nextInt(2)));
                if (r.nextFloat() < 0.1f) out.add(new ItemStack(Kind.SAPLINGS[c]));
            }
            case STONE, ORE -> { ItemStack p = primary(); p.setCount(n); out.add(p); }
            case FARM -> {
                ItemStack seed = primary();
                BlockState crop = grownCrop(seed);
                if (crop != null) for (ItemStack d : Block.getDrops(crop, l, worldPosition, null)) { d.setCount(Math.min(d.getMaxStackSize(), d.getCount() * n)); out.add(d); }
                seedIdx = Math.floorMod(seedIdx + 1, 3);
            }
        }
        for (ItemStack s : out) { produced += s.getCount(); put(s); }
    }

    public static void tick(Level l, BlockPos p, BlockState s, StationBE be) { be.serverTick((ServerLevel) l); }

    private void serverTick(ServerLevel l) {
        if (++look >= 10) { look = 0; refreshLook(); }
        ItemStack ball = inv.getItem(BALL);
        CompoundTag mob = mobTag(ball);
        boolean was = working;
        if (mob == null) { working = false; if (status != ST_DEAD || ball.isEmpty()) status = ST_NOBALL; }
        else {
            ItemStack prim = primary();
            if (prim.isEmpty()) { status = ST_NOCFG; working = false; }
            else if (!room(prim)) { status = ST_FULL; working = false; }
            else {
                status = ST_OK; working = true;
                total = cycleTicks(mob);
                if (++progress >= total) { progress = 0; produce(l, mob); inv.setChanged(); }
                if (l.getGameTime() % 20 == 0) age(mob, ball);
            }
        }
        if (was != working || l.getGameTime() % 20 == 0) sync();
    }

    /** working costs lifespan; food from the food slot buys a day back; at zero the mob dies and the ball comes back empty */
    private void age(CompoundTag mob, ItemStack ball) {
        int life = Ally.life(mob) - (int) Math.round(20 * Math.pow(0.7, chips(ChipItem.Type.LIFE)));
        ItemStack food = inv.getItem(FOOD);
        if (life < 2 * Ally.DAY && food.isEdible()) { food.shrink(1); life += Ally.DAY; }
        Ally.setLife(mob, life);
        if (life <= 0) {
            inv.setItem(BALL, new ItemStack(ball.is(ZaiaPokeball.MASTER_FULL.get()) ? ZaiaPokeball.MASTER.get() : ZaiaPokeball.BALL.get()));
            status = ST_DEAD; working = false; progress = 0;
            var pl = level.getNearestPlayer(worldPosition.getX(), worldPosition.getY(), worldPosition.getZ(), 32, false);
            if (pl != null) pl.sendSystemMessage(Component.translatable("msg.zaiapokeball.worker_died", ball.getHoverName()).withStyle(ChatFormatting.GRAY));
        }
        inv.setChanged();
    }

    private boolean touch(int dx, int dz) {
        BlockEntity b = level.getBlockEntity(worldPosition.offset(dx, 0, dz));
        return b != null && !(b instanceof StationPart.PartBE) && !(b instanceof StationBE);
    }
    private void refreshLook() {
        int k = rot();
        int[] a = Kind.rotI(k, -1, 0), b = Kind.rotI(k, 0, -1);
        BlockState s = getBlockState();
        BlockState n = s.setValue(StationBlock.PORT_A, touch(a[0], a[1])).setValue(StationBlock.PORT_B, touch(b[0], b[1])).setValue(StationBlock.LOADED, !inv.getItem(BALL).isEmpty())
                .setValue(StationBlock.MASTER, inv.getItem(BALL).is(ZaiaPokeball.MASTER.get()) || inv.getItem(BALL).is(ZaiaPokeball.MASTER_FULL.get()));
        if (n != s) level.setBlock(worldPosition, n, 3);
    }

    private void sync() {
        ItemStack b = inv.getItem(BALL);
        int h = (b.isEmpty() ? 0 : b.getItem().hashCode() * 31 + (b.getTag() == null ? 0 : b.getTag().getCompound("Mob").getString("id").hashCode())) * 2 + (working ? 1 : 0);
        if (h != syncHash) { syncHash = h; level.sendBlockUpdated(worldPosition, getBlockState(), getBlockState(), 3); }
    }

    // ---- client sync ----
    @Override public CompoundTag getUpdateTag() {
        CompoundTag t = new CompoundTag();
        ItemStack b = inv.getItem(BALL);
        if (!b.isEmpty()) t.put("Ball", b.save(new CompoundTag()));
        t.putBoolean("Working", working);
        return t;
    }
    @Override public Packet<ClientGamePacketListener> getUpdatePacket() { return ClientboundBlockEntityDataPacket.create(this); }
    @Override public void handleUpdateTag(CompoundTag t) { readClient(t); }
    @Override public void onDataPacket(net.minecraft.network.Connection c, ClientboundBlockEntityDataPacket p) { if (p.getTag() != null) readClient(p.getTag()); }
    private void readClient(CompoundTag t) {
        clientBall = t.contains("Ball") ? ItemStack.of(t.getCompound("Ball")) : ItemStack.EMPTY;
        clientWorking = t.getBoolean("Working");
    }
    @Override public AABB getRenderBoundingBox() { return new AABB(worldPosition).inflate(3); }

    // ---- pipes ----
    private final LazyOptional<IItemHandler> items = LazyOptional.of(() -> new IItemHandler() {
        @Override public int getSlots() { return SIZE; }
        @Override public @NotNull ItemStack getStackInSlot(int i) { return inv.getItem(i); }
        @Override public @NotNull ItemStack insertItem(int i, @NotNull ItemStack st, boolean sim) {
            if (i != FOOD || !st.isEdible()) return st;
            ItemStack cur = inv.getItem(FOOD);
            if (!cur.isEmpty() && !ItemStack.isSameItemSameTags(cur, st)) return st;
            int n = Math.min(st.getCount(), st.getMaxStackSize() - cur.getCount());
            if (n <= 0) return st;
            if (!sim) { if (cur.isEmpty()) inv.setItem(FOOD, st.copyWithCount(n)); else cur.grow(n); inv.setChanged(); }
            return st.copyWithCount(st.getCount() - n);
        }
        @Override public @NotNull ItemStack extractItem(int i, int n, boolean sim) {
            if (i < OUT0) return ItemStack.EMPTY;
            ItemStack cur = inv.getItem(i);
            if (cur.isEmpty()) return ItemStack.EMPTY;
            ItemStack r = cur.copyWithCount(Math.min(n, cur.getCount()));
            if (!sim) { cur.shrink(r.getCount()); inv.setChanged(); }
            return r;
        }
        @Override public int getSlotLimit(int i) { return 64; }
        @Override public boolean isItemValid(int i, @NotNull ItemStack st) { return i == FOOD && st.isEdible(); }
    });
    @NotNull @Override public <T> LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
        return cap == ForgeCapabilities.ITEM_HANDLER ? items.cast() : super.getCapability(cap, side);
    }
    @Override public void invalidateCaps() { super.invalidateCaps(); items.invalidate(); }

    // ---- save ----
    @Override protected void saveAdditional(CompoundTag t) {
        super.saveAdditional(t);
        t.put("Inv", inv.createTag());
        t.putInt("Choice", choice); t.putInt("Progress", progress); t.putInt("Seed", seedIdx); t.putLong("Made", produced);
    }
    @Override public void load(CompoundTag t) {
        super.load(t);
        inv.fromTag(t.getList("Inv", 10));
        choice = t.getInt("Choice"); progress = t.getInt("Progress"); seedIdx = t.getInt("Seed"); produced = t.getLong("Made");
    }
    void dropAll(Level l, BlockPos c) {
        for (int i = 0; i < SIZE; i++) Containers.dropItemStack(l, c.getX() + .5, c.getY() + .5, c.getZ() + .5, inv.getItem(i));
        inv.clearContent();
    }

    // ---- menu ----
    final ContainerData data = new ContainerData() {
        @Override public int get(int i) {
            CompoundTag mob = mobTag(inv.getItem(BALL));
            return switch (i) {
                case 0 -> progress;
                case 1 -> total;
                case 2 -> mob == null ? 0 : Ally.life(mob) / 20;
                case 3 -> choice;
                default -> status;
            };
        }
        @Override public void set(int i, int v) { }
        @Override public int getCount() { return 5; }
    };
    @Override public Component getDisplayName() { return Component.translatable("block.zaiapokeball." + kind().id); }
    @Nullable @Override public AbstractContainerMenu createMenu(int id, Inventory pi, Player p) { return new StationMenu(id, pi, this); }

    /** for the automatic test */
    public SimpleContainer inventory() { return inv; }
    public void setChoice(int c) { choice = c; setChanged(); }
    public int status() { return status; }
}

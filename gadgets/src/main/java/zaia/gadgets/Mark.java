package zaia.gadgets;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.FriendlyByteBuf;

/** One marked location: kind 0 = structure, 1 = biome. y == NO_Y when the height is not known (structures). */
public record Mark(int kind, String id, int x, int y, int z, String dim) {
    public static final int NO_Y = -9999;

    public void write(FriendlyByteBuf b) {
        b.writeVarInt(kind); b.writeUtf(id, 256); b.writeInt(x); b.writeInt(y); b.writeInt(z); b.writeUtf(dim, 256);
    }

    public static Mark read(FriendlyByteBuf b) {
        return new Mark(b.readVarInt(), b.readUtf(256), b.readInt(), b.readInt(), b.readInt(), b.readUtf(256));
    }

    public CompoundTag toTag() {
        CompoundTag t = new CompoundTag();
        t.putInt("k", kind); t.putString("id", id); t.putInt("x", x); t.putInt("y", y); t.putInt("z", z); t.putString("d", dim);
        return t;
    }

    public static Mark fromTag(CompoundTag t) {
        return new Mark(t.getInt("k"), t.getString("id"), t.getInt("x"), t.getInt("y"), t.getInt("z"), t.getString("d"));
    }
}

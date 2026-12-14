package zaia.godench;

import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkEvent;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.function.Supplier;

public final class Net {
    private static final String V = "1";
    public static final SimpleChannel CH = NetworkRegistry.newSimpleChannel(new ResourceLocation(GodEnchanted.ID, "main"), () -> V, V::equals, V::equals);

    public static void init() {
        CH.registerMessage(0, Apply.class, Apply::enc, Apply::dec, Apply::handle);
    }

    /** client -> server: wanted levels (0 removes) for the enchantments that were changed in the GUI */
    public record Apply(String[] ids, int[] levels) {
        static void enc(Apply m, FriendlyByteBuf b) {
            b.writeVarInt(m.ids.length);
            for (int i = 0; i < m.ids.length; i++) { b.writeUtf(m.ids[i], 128); b.writeVarInt(m.levels[i]); }
        }

        static Apply dec(FriendlyByteBuf b) {
            int n = Math.min(b.readVarInt(), 512);
            String[] ids = new String[n]; int[] lv = new int[n];
            for (int i = 0; i < n; i++) { ids[i] = b.readUtf(128); lv[i] = b.readVarInt(); }
            return new Apply(ids, lv);
        }

        static void handle(Apply m, Supplier<NetworkEvent.Context> c) {
            c.get().enqueueWork(() -> {
                ServerPlayer p = c.get().getSender();
                if (p != null && p.containerMenu instanceof GodEnchantedMenu menu && menu.stillValid(p)) menu.apply(p, m.ids, m.levels);
            });
            c.get().setPacketHandled(true);
        }
    }

    private Net() { }
}

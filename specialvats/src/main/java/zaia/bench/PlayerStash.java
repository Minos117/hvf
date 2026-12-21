package zaia.bench;

import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** Pip-Boy stash: a personal Vault (54 kinds, huge counts) saved in the player's persistent data, so it survives death. Its weight counts as carried. */
public final class PlayerStash {
    private static final String KEY = "zaiaStash";
    private record Held(ServerPlayer owner, Vault v) { }
    private static final Map<UUID, Held> CACHE = new HashMap<>();

    private PlayerStash() { }

    public static Vault of(ServerPlayer p) {
        Held h = CACHE.get(p.getUUID());
        if (h != null && h.owner == p) return h.v;
        Vault v = new Vault();
        CompoundTag pers = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        if (pers.contains(KEY)) v.load(pers.getCompound(KEY));
        v.changed = () -> {
            CompoundTag root = p.getPersistentData();
            CompoundTag pe = root.getCompound(Player.PERSISTED_NBT_TAG);
            pe.put(KEY, v.save());
            root.put(Player.PERSISTED_NBT_TAG, pe);
        };
        CACHE.put(p.getUUID(), new Held(p, v));
        return v;
    }

    /** total weight of everything in the stash; unit weight comes from the Pip-Boy weight table */
    public static double weight(ServerPlayer p, java.util.function.ToDoubleFunction<net.minecraft.world.item.ItemStack> unit) {
        Vault v = of(p);
        double t = 0;
        for (int i = 0; i < Vault.SLOTS; i++) if (v.cnt[i] > 0) t += unit.applyAsDouble(v.keys[i]) * v.cnt[i];
        return t;
    }

    public static void forget(UUID id) { CACHE.remove(id); }
}

package zaia.gadgets;

import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.nbt.ListTag;
import net.minecraft.nbt.Tag;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.network.PacketDistributor;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/**
 * Server side of the iDroid scanner. Finds the nearest structure or biome with the same world-generation lookups the
 * /locate command uses (so every vanilla and modded structure/biome works), stores the marks on the player and syncs them.
 */
public final class Locator {
    public static final int MAX_MARKS = 12, STRUCT_RADIUS = 100, BIOME_RADIUS = 2500, COOLDOWN_TICKS = 40;
    public static final int FOUND = 0, NOT_FOUND = 1, COOLDOWN = 2, UNKNOWN = 3;
    private static final String KEY = "zaia_marks";
    private static final Map<UUID, Long> LAST = new HashMap<>();

    public static List<Mark> load(ServerPlayer p) {
        List<Mark> out = new ArrayList<>();
        CompoundTag per = p.getPersistentData().getCompound(Player.PERSISTED_NBT_TAG);
        ListTag l = per.getList(KEY, Tag.TAG_COMPOUND);
        for (int i = 0; i < l.size(); i++) out.add(Mark.fromTag(l.getCompound(i)));
        return out;
    }

    private static void save(ServerPlayer p, List<Mark> marks) {
        CompoundTag pd = p.getPersistentData();
        CompoundTag per = pd.getCompound(Player.PERSISTED_NBT_TAG);
        ListTag l = new ListTag();
        for (Mark m : marks) l.add(m.toTag());
        per.put(KEY, l);
        pd.put(Player.PERSISTED_NBT_TAG, per);
    }

    public static void sync(ServerPlayer p) {
        Net.CH.send(PacketDistributor.PLAYER.with(() -> p), new Net.Marks(load(p)));
        List<String> ids = new ArrayList<>();
        for (ResourceLocation rl : p.server.registryAccess().registryOrThrow(Registries.STRUCTURE).keySet()) ids.add(rl.toString());
        Net.CH.send(PacketDistributor.PLAYER.with(() -> p), new Net.Structs(ids));
    }

    private static void status(ServerPlayer p, String id, int code) {
        Net.CH.send(PacketDistributor.PLAYER.with(() -> p), new Net.Status(id, code));
    }

    public static void search(ServerPlayer p, int kind, String id) {
        long now = p.level().getGameTime();
        Long last = LAST.get(p.getUUID());
        if (last != null && now - last < COOLDOWN_TICKS) { status(p, id, COOLDOWN); return; }
        LAST.put(p.getUUID(), now);
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null || !(p.level() instanceof ServerLevel sl)) { status(p, id, UNKNOWN); return; }
        BlockPos origin = p.blockPosition(), found = null;
        int y = Mark.NO_Y;
        try {
            if (kind == 0) {
                Registry<Structure> reg = sl.registryAccess().registryOrThrow(Registries.STRUCTURE);
                Optional<Holder.Reference<Structure>> h = reg.getHolder(ResourceKey.create(Registries.STRUCTURE, rl));
                if (h.isEmpty()) { status(p, id, UNKNOWN); return; }
                Pair<BlockPos, Holder<Structure>> r = sl.getChunkSource().getGenerator()
                        .findNearestMapStructure(sl, HolderSet.direct(h.get()), origin, STRUCT_RADIUS, false);
                if (r != null) found = r.getFirst();
            } else {
                Registry<Biome> reg = sl.registryAccess().registryOrThrow(Registries.BIOME);
                ResourceKey<Biome> key = ResourceKey.create(Registries.BIOME, rl);
                if (!reg.containsKey(key)) { status(p, id, UNKNOWN); return; }
                Pair<BlockPos, Holder<Biome>> r = sl.findClosestBiome3d(hb -> hb.is(key), origin, BIOME_RADIUS, 32, 64);
                if (r != null) { found = r.getFirst(); y = found.getY(); }
            }
        } catch (Exception e) {
            status(p, id, UNKNOWN);
            return;
        }
        if (found == null) { status(p, id, NOT_FOUND); return; }
        String dim = sl.dimension().location().toString();
        List<Mark> marks = load(p);
        marks.removeIf(m -> m.kind() == kind && m.id().equals(id) && m.dim().equals(dim));
        marks.add(0, new Mark(kind, id, found.getX(), y, found.getZ(), dim));
        while (marks.size() > MAX_MARKS) marks.remove(marks.size() - 1);
        save(p, marks);
        sync(p);
        status(p, id, FOUND);
    }

    public static void remove(ServerPlayer p, int kind, String id, String dim) {
        List<Mark> marks = load(p);
        if (id.isEmpty()) marks.clear();
        else marks.removeIf(m -> m.kind() == kind && m.id().equals(id) && m.dim().equals(dim));
        save(p, marks);
        sync(p);
    }

    @SubscribeEvent public void onLogin(PlayerEvent.PlayerLoggedInEvent e) { if (e.getEntity() instanceof ServerPlayer p) sync(p); }
    @SubscribeEvent public void onRespawn(PlayerEvent.PlayerRespawnEvent e) { if (e.getEntity() instanceof ServerPlayer p) sync(p); }
    @SubscribeEvent public void onDim(PlayerEvent.PlayerChangedDimensionEvent e) { if (e.getEntity() instanceof ServerPlayer p) sync(p); }
}

package zaia.pipboy;

import com.mojang.datafixers.util.Pair;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.core.Registry;
import net.minecraft.core.registries.Registries;
import net.minecraft.resources.ResourceKey;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.level.biome.Biome;
import net.minecraft.world.level.levelgen.structure.Structure;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;

/** Server side of the map's place finder (replaces the iDroid scanner): nearest structure / biome via the same lookups as /locate. */
public final class Finder {
    public static final int FOUND = 0, NOT_FOUND = 1, COOLDOWN = 2, UNKNOWN = 3;
    static final int STRUCT_RADIUS = 100, BIOME_RADIUS = 2500, COOLDOWN_TICKS = 40;
    private static final Map<UUID, Long> LAST = new HashMap<>();

    public static void sendStructs(ServerPlayer p) {
        List<String> ids = new ArrayList<>();
        for (ResourceLocation rl : p.server.registryAccess().registryOrThrow(Registries.STRUCTURE).keySet()) ids.add(rl.toString());
        Net.toClient(p, new Net.Structs(ids));
    }

    private static void reply(ServerPlayer p, int kind, String id, int code, int x, int z, String dim) {
        Net.toClient(p, new Net.Result(kind, id, code, x, z, dim));
    }

    public static void search(ServerPlayer p, int kind, String id) {
        long now = p.level().getGameTime();
        Long last = LAST.get(p.getUUID());
        if (last != null && now - last < COOLDOWN_TICKS) { reply(p, kind, id, COOLDOWN, 0, 0, ""); return; }
        LAST.put(p.getUUID(), now);
        ResourceLocation rl = ResourceLocation.tryParse(id);
        if (rl == null || !(p.level() instanceof ServerLevel sl)) { reply(p, kind, id, UNKNOWN, 0, 0, ""); return; }
        BlockPos origin = p.blockPosition(), found = null;
        try {
            if (kind == 0) {
                Registry<Structure> reg = sl.registryAccess().registryOrThrow(Registries.STRUCTURE);
                Optional<Holder.Reference<Structure>> h = reg.getHolder(ResourceKey.create(Registries.STRUCTURE, rl));
                if (h.isEmpty()) { reply(p, kind, id, UNKNOWN, 0, 0, ""); return; }
                Pair<BlockPos, Holder<Structure>> r = sl.getChunkSource().getGenerator()
                        .findNearestMapStructure(sl, HolderSet.direct(h.get()), origin, STRUCT_RADIUS, false);
                if (r != null) found = r.getFirst();
            } else {
                Registry<Biome> reg = sl.registryAccess().registryOrThrow(Registries.BIOME);
                ResourceKey<Biome> key = ResourceKey.create(Registries.BIOME, rl);
                if (!reg.containsKey(key)) { reply(p, kind, id, UNKNOWN, 0, 0, ""); return; }
                Pair<BlockPos, Holder<Biome>> r = sl.findClosestBiome3d(hb -> hb.is(key), origin, BIOME_RADIUS, 32, 64);
                if (r != null) found = r.getFirst();
            }
        } catch (Exception e) {
            reply(p, kind, id, UNKNOWN, 0, 0, "");
            return;
        }
        if (found == null) { reply(p, kind, id, NOT_FOUND, 0, 0, ""); return; }
        reply(p, kind, id, FOUND, found.getX(), found.getZ(), sl.dimension().location().toString());
    }

    @SubscribeEvent public void onLogin(PlayerEvent.PlayerLoggedInEvent e) { if (e.getEntity() instanceof ServerPlayer p) sendStructs(p); }
    @SubscribeEvent public void onRespawn(PlayerEvent.PlayerRespawnEvent e) { if (e.getEntity() instanceof ServerPlayer p) sendStructs(p); }
}

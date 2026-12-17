package zaia.pipboy;

import net.minecraft.client.Minecraft;
import net.minecraft.world.level.storage.LevelResource;
import net.minecraftforge.fml.loading.FMLPaths;

import java.nio.file.Path;

/** Identifies the world / server the player is in, so favourites and map marks do not leak from one world into another. */
final class WorldKey {
    private WorldKey() { }

    static String key() {
        try {
            var mc = Minecraft.getInstance();
            var sp = mc.getSingleplayerServer();
            if (sp != null) {
                Path n = sp.getWorldPath(LevelResource.ROOT).toAbsolutePath().normalize().getFileName();
                if (n != null) return "sp_" + clean(n.toString());
            }
            if (mc.getCurrentServer() != null) return "mp_" + clean(mc.getCurrentServer().ip);
        } catch (Exception ignored) { }
        return "default";
    }

    private static String clean(String s) { return s.replaceAll("[^\\p{L}\\p{N}._-]", "_"); }

    static Path file(String kind, String ext) {
        Path dir = FMLPaths.CONFIGDIR.get().resolve("pipboy-" + kind);
        try { java.nio.file.Files.createDirectories(dir); } catch (Exception ignored) { }
        return dir.resolve(key() + "." + ext);
    }
}

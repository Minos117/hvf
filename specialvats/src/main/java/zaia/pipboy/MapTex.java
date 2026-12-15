package zaia.pipboy;

import com.mojang.blaze3d.platform.NativeImage;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.texture.DynamicTexture;
import net.minecraft.core.BlockPos;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.tags.FluidTags;
import net.minecraft.world.level.material.MapColor;
import net.minecraft.world.level.levelgen.Heightmap;

/** A top-down terrain picture (vanilla map colours) of the loaded chunks around a point, drawn into a dynamic texture. */
final class MapTex {
    final int n;
    final ResourceLocation rl;
    private final DynamicTexture tex;
    private int cx = Integer.MIN_VALUE, cz, scale;
    private long last;
    private String dim = "";

    MapTex(int n, String name) {
        this.n = n;
        tex = new DynamicTexture(n, n, true);
        rl = new ResourceLocation("pipboy", "map_" + name);
        Minecraft.getInstance().getTextureManager().register(rl, tex);
    }

    /** redraw when the centre moved a lot, the zoom changed, or every periodMs */
    void update(Minecraft mc, int x, int z, int sc, long periodMs) {
        ClientLevel lv = mc.level;
        if (lv == null || mc.player == null) return;
        long now = System.currentTimeMillis();
        String d = lv.dimension().location().toString();
        boolean moved = cx == Integer.MIN_VALUE || Math.abs(x - cx) > n * sc / 6 || Math.abs(z - cz) > n * sc / 6;
        if (!moved && sc == scale && d.equals(dim) && now - last < periodMs) return;
        cx = x; cz = z; scale = sc; dim = d; last = now;
        boolean ceil = lv.dimensionType().hasCeiling();
        int py = mc.player.getBlockY();
        NativeImage img = tex.getPixels();
        if (img == null) return;
        for (int pz = 0; pz < n; pz++) {
            for (int px = 0; px < n; px++) {
                img.setPixelRGBA(px, pz, sample(lv, cx + (px - n / 2) * sc, cz + (pz - n / 2) * sc, sc, ceil, py));
            }
        }
        tex.upload();
    }

    int centerX() { return cx; }
    int centerZ() { return cz; }
    int scale() { return scale; }

    private static int top(ClientLevel lv, int x, int z, boolean ceil, int py) {
        if (!ceil) return lv.getHeight(Heightmap.Types.WORLD_SURFACE, x, z) - 1;
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos();
        int hi = Math.min(lv.getMaxBuildHeight() - 1, py + 6);
        for (int y = hi; y > lv.getMinBuildHeight(); y--) {
            p.set(x, y, z);
            if (!lv.getBlockState(p).isAir()) continue;
            p.set(x, y - 1, z);
            if (!lv.getBlockState(p).isAir()) return y - 1;
        }
        return lv.getMinBuildHeight();
    }

    private static int sample(ClientLevel lv, int x, int z, int sc, boolean ceil, int py) {
        if (!lv.hasChunk(x >> 4, z >> 4)) return 0xFF181410;
        int y = top(lv, x, z, ceil, py);
        BlockPos.MutableBlockPos p = new BlockPos.MutableBlockPos(x, y, z);
        var st = lv.getBlockState(p);
        MapColor mc = st.getMapColor(lv, p);
        for (int i = 0; i < 6 && mc == MapColor.NONE && y > lv.getMinBuildHeight(); i++) { p.setY(--y); st = lv.getBlockState(p); mc = st.getMapColor(lv, p); }
        MapColor.Brightness b = MapColor.Brightness.NORMAL;
        if (st.getFluidState().is(FluidTags.WATER)) {
            int depth = 0;
            while (depth < 12 && lv.getBlockState(p.setY(y - depth - 1)).getFluidState().is(FluidTags.WATER)) depth++;
            b = depth < 3 ? MapColor.Brightness.HIGH : depth < 7 ? MapColor.Brightness.NORMAL : MapColor.Brightness.LOW;
        } else {
            int ny = lv.hasChunk(x >> 4, (z - sc) >> 4) ? top(lv, x, z - sc, ceil, py) : y;
            b = ny > y ? MapColor.Brightness.LOW : ny < y ? MapColor.Brightness.HIGH : MapColor.Brightness.NORMAL;
        }
        return mc == MapColor.NONE ? 0xFF181410 : mc.calculateRGBColor(b);
    }
}

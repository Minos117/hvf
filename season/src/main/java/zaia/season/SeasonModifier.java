package zaia.season;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.Holder;
import net.minecraft.core.HolderSet;
import net.minecraft.world.level.biome.Biome;
import net.minecraftforge.common.world.BiomeModifier;
import net.minecraftforge.common.world.ModifiableBiomeInfo;

/** Applied when a world loads: winter makes rainy biomes cold (rain becomes snow, water edges freeze), and the grass/leaf colours follow the season. */
public record SeasonModifier(HolderSet<Biome> biomes) implements BiomeModifier {
    public static final Codec<SeasonModifier> CODEC = RecordCodecBuilder.create(b ->
            b.group(Biome.LIST_CODEC.fieldOf("biomes").forGetter(SeasonModifier::biomes)).apply(b, SeasonModifier::new));

    @Override
    public void modify(Holder<Biome> biome, Phase phase, ModifiableBiomeInfo.BiomeInfo.Builder builder) {
        if (phase != Phase.MODIFY || !biomes.contains(biome)) return;
        Season s = Season.now();
        if (s == Season.NONE) return;
        var climate = builder.getClimateSettings();
        String id = biome.unwrapKey().map(k -> k.location().getPath()).orElse("");
        boolean water = id.contains("ocean") || id.contains("river");
        if (s == Season.WINTER && Cfg.WINTER_SNOW && climate.hasPrecipitation() && !water) climate.setTemperature(-0.3f);
        if (!Cfg.COLORS) return;
        var fx = builder.getSpecialEffects();
        switch (s) {
            case WINTER -> fx.grassColorOverride(0x9DB59A).foliageColorOverride(0x8FA88A);   // pale, cold green
            case SUMMER -> fx.grassColorOverride(0xBFAF5A).foliageColorOverride(0xA39B4A);   // dry yellow
            case RAINY -> fx.grassColorOverride(0x3FA83A).foliageColorOverride(0x2F9E2F);    // lush green
            case AUTUMN -> fx.grassColorOverride(0x9C9A3E).foliageColorOverride(0xD9731A);   // olive grass, orange leaves
            default -> { }
        }
    }

    @Override
    public Codec<? extends BiomeModifier> codec() { return CODEC; }
}

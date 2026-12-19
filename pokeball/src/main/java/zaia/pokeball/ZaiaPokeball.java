package zaia.pokeball;

import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.item.CreativeModeTabs;
import net.minecraft.world.item.Item;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.event.BuildCreativeModeTabContentsEvent;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.event.lifecycle.FMLClientSetupEvent;
import net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

@Mod(ZaiaPokeball.ID)
public class ZaiaPokeball {
    public static final String ID = "zaiapokeball";
    public static final DeferredRegister<Item> ITEMS = DeferredRegister.create(ForgeRegistries.ITEMS, ID);
    public static final DeferredRegister<EntityType<?>> ENTITIES = DeferredRegister.create(ForgeRegistries.ENTITY_TYPES, ID);

    public static final RegistryObject<Item> BALL = ITEMS.register("pokeball", () -> new BallItem(new Item.Properties().stacksTo(16), false));
    public static final RegistryObject<Item> FULL = ITEMS.register("pokeball_full", () -> new BallItem(new Item.Properties().stacksTo(1), true));
    public static final RegistryObject<EntityType<PokeballEntity>> THROWN = ENTITIES.register("pokeball",
            () -> EntityType.Builder.<PokeballEntity>of(PokeballEntity::new, MobCategory.MISC).sized(0.25f, 0.25f).clientTrackingRange(4).updateInterval(10).build("pokeball"));

    public ZaiaPokeball() {
        var bus = FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        ENTITIES.register(bus);
        bus.addListener((BuildCreativeModeTabContentsEvent e) -> { if (e.getTabKey() == CreativeModeTabs.TOOLS_AND_UTILITIES) e.accept(BALL); });
        if (net.minecraftforge.fml.loading.FMLEnvironment.dist == Dist.CLIENT)
            bus.addListener((FMLClientSetupEvent e) -> e.enqueueWork(() ->
                    net.minecraft.client.renderer.entity.EntityRenderers.register(THROWN.get(), net.minecraft.client.renderer.entity.ThrownItemRenderer::new)));
    }
}

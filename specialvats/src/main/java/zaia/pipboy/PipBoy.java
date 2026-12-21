package zaia.pipboy;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.effect.MobEffectInstance;
import net.minecraft.world.effect.MobEffects;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.ModLoadingContext;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.config.ModConfig;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

@Mod("pipboy")
public class PipBoy {
    /** keepInventory is always on: set when a world starts and re-checked every 10 s in case something turns it off */
    @net.minecraftforge.eventbus.api.SubscribeEvent
    public void keepOnStart(net.minecraftforge.event.server.ServerStartedEvent e) { keep(e.getServer()); }

    @net.minecraftforge.eventbus.api.SubscribeEvent
    public void keepTick(net.minecraftforge.event.TickEvent.ServerTickEvent e) {
        if (e.phase == net.minecraftforge.event.TickEvent.Phase.END && e.getServer().getTickCount() % 200 == 0) keep(e.getServer());
    }

    private static void keep(net.minecraft.server.MinecraftServer srv) {
        var rule = srv.getGameRules().getRule(net.minecraft.world.level.GameRules.RULE_KEEPINVENTORY);
        if (!rule.get()) rule.set(true, srv);
    }

    private static final Map<UUID, float[]> SENT = new ConcurrentHashMap<>();

    static final net.minecraftforge.registries.DeferredRegister<net.minecraft.world.item.Item> ITEMS =
        net.minecraftforge.registries.DeferredRegister.create(net.minecraftforge.registries.ForgeRegistries.ITEMS, "pipboy");
    /** hidden model carrier: no recipe, not in any creative tab. Only used to draw the Pip-Boy on the wrist. */
    public static final net.minecraftforge.registries.RegistryObject<net.minecraft.world.item.Item> PIP_BOY = ITEMS.register("pip_boy",
        () -> new net.minecraft.world.item.Item(new net.minecraft.world.item.Item.Properties().stacksTo(1)));

    /** Super Stimpak: hold right click, heals 16 HP (8 hearts) and gives Regeneration; 2 s cooldown */
    public static final net.minecraftforge.registries.RegistryObject<net.minecraft.world.item.Item> SUPER_STIMPAK = ITEMS.register("super_stimpak",
        () -> new net.minecraft.world.item.Item(new net.minecraft.world.item.Item.Properties().stacksTo(8)) {
            @Override public int getUseDuration(net.minecraft.world.item.ItemStack s) { return 24; }
            @Override public net.minecraft.world.item.UseAnim getUseAnimation(net.minecraft.world.item.ItemStack s) { return net.minecraft.world.item.UseAnim.BOW; }
            @Override
            public net.minecraft.world.InteractionResultHolder<net.minecraft.world.item.ItemStack> use(net.minecraft.world.level.Level lv, net.minecraft.world.entity.player.Player p, net.minecraft.world.InteractionHand h) {
                if ((p.getHealth() >= p.getMaxHealth() && java.util.stream.IntStream.range(0, Limb.N).allMatch(i -> (lv.isClientSide ? Net.limbs : Limb.get(p))[i] >= 100)) || p.getCooldowns().isOnCooldown(this)) return net.minecraft.world.InteractionResultHolder.fail(p.getItemInHand(h));
                p.startUsingItem(h);
                return net.minecraft.world.InteractionResultHolder.consume(p.getItemInHand(h));
            }
            @Override
            public net.minecraft.world.item.ItemStack finishUsingItem(net.minecraft.world.item.ItemStack s, net.minecraft.world.level.Level lv, net.minecraft.world.entity.LivingEntity e) {
                if (!lv.isClientSide) {
                    e.heal(16f);
                    if (e instanceof net.minecraft.server.level.ServerPlayer sp) Limb.healAll(sp, 100, true);
                    e.addEffect(new MobEffectInstance(MobEffects.REGENERATION, 120, 1));
                    lv.playSound(null, e.getX(), e.getY(), e.getZ(), net.minecraft.sounds.SoundEvents.BREWING_STAND_BREW, net.minecraft.sounds.SoundSource.PLAYERS, 1f, 1.6f);
                }
                if (e instanceof net.minecraft.world.entity.player.Player pl) {
                    pl.getCooldowns().addCooldown(this, 40);
                    if (!pl.getAbilities().instabuild) s.shrink(1);
                }
                return s;
            }
        });

    /** RadAway: hold right click, removes 300 RAD (only when you have some); 2 s cooldown */
    public static final net.minecraftforge.registries.RegistryObject<net.minecraft.world.item.Item> RADAWAY = ITEMS.register("radaway",
        () -> new net.minecraft.world.item.Item(new net.minecraft.world.item.Item.Properties().stacksTo(8)) {
            @Override public int getUseDuration(net.minecraft.world.item.ItemStack s) { return 32; }
            @Override public net.minecraft.world.item.UseAnim getUseAnimation(net.minecraft.world.item.ItemStack s) { return net.minecraft.world.item.UseAnim.DRINK; }
            @Override
            public net.minecraft.world.InteractionResultHolder<net.minecraft.world.item.ItemStack> use(net.minecraft.world.level.Level lv, net.minecraft.world.entity.player.Player p, net.minecraft.world.InteractionHand h) {
                var d = zaia.vats.SpecialData.of(p);
                if (d == null || d.rad <= 0 || p.getCooldowns().isOnCooldown(this)) return net.minecraft.world.InteractionResultHolder.fail(p.getItemInHand(h));
                p.startUsingItem(h);
                return net.minecraft.world.InteractionResultHolder.consume(p.getItemInHand(h));
            }
            @Override
            public net.minecraft.world.item.ItemStack finishUsingItem(net.minecraft.world.item.ItemStack s, net.minecraft.world.level.Level lv, net.minecraft.world.entity.LivingEntity e) {
                if (e instanceof net.minecraft.server.level.ServerPlayer sp) {
                    zaia.vats.Rad.add(sp, -300);
                    lv.playSound(null, e.getX(), e.getY(), e.getZ(), net.minecraft.sounds.SoundEvents.GENERIC_DRINK, net.minecraft.sounds.SoundSource.PLAYERS, 1f, 0.9f);
                }
                if (e instanceof net.minecraft.world.entity.player.Player pl) {
                    pl.getCooldowns().addCooldown(this, 40);
                    if (!pl.getAbilities().instabuild) s.shrink(1);
                }
                return s;
            }
        });

    private static net.minecraftforge.registries.RegistryObject<net.minecraft.world.item.Item> limbItem(int kind, int stack) {
        return ITEMS.register(Limb.ITEM[kind], () -> new LimbItem(kind, stack));
    }
    public static final net.minecraftforge.registries.RegistryObject<net.minecraft.world.item.Item> BANDAGE = limbItem(Limb.BANDAGE, 16),
        SPLINT = limbItem(Limb.SPLINT, 8), POULTICE = limbItem(Limb.POULTICE, 16), STIMPAK = limbItem(Limb.STIMPAK, 8), MEDKIT = limbItem(Limb.MEDKIT, 4);

    private static void tab(net.minecraftforge.event.BuildCreativeModeTabContentsEvent e) {
        if (e.getTabKey() == net.minecraft.world.item.CreativeModeTabs.FOOD_AND_DRINKS) { e.accept(SUPER_STIMPAK); e.accept(RADAWAY); e.accept(BANDAGE); e.accept(SPLINT); e.accept(POULTICE); e.accept(STIMPAK); e.accept(MEDKIT); }
    }

    public PipBoy() {
        Weights.load();
        Net.init();
        ModLoadingContext.get().registerConfig(ModConfig.Type.CLIENT, PipConfig.SPEC);
        var bus = net.minecraftforge.fml.javafmlmod.FMLJavaModLoadingContext.get().getModEventBus();
        ITEMS.register(bus);
        bus.addListener(PipBoy::tab);
        MinecraftForge.EVENT_BUS.register(this);
        MinecraftForge.EVENT_BUS.register(new Limb());
        MinecraftForge.EVENT_BUS.register(new Finder());
    }

    /** once a second: tell the player how much they carry; too heavy means slow */
    @SubscribeEvent
    public void tick(TickEvent.PlayerTickEvent e) {
        if (e.phase != TickEvent.Phase.END || !(e.player instanceof ServerPlayer p) || p.tickCount % 20 != 0) return;
        float stash = (float) zaia.bench.PlayerStash.weight(p, Weights::unit);
        float cur = (float) Weights.total(p.getInventory()) + stash, max = (float) Weights.capacity(p);
        float[] last = SENT.get(p.getUUID());
        if (last == null || last[0] != cur || last[1] != max || last[2] != stash) {
            SENT.put(p.getUUID(), new float[]{cur, max, stash});
            Net.send(p, cur, max, stash);
        }
        if (cur > max && !p.isCreative() && !p.isSpectator()) {
            int amp = cur > max * 1.3f ? 2 : cur > max * 1.1f ? 1 : 0;
            p.addEffect(new MobEffectInstance(MobEffects.MOVEMENT_SLOWDOWN, 50, amp, false, false, false));
        }
    }

    @SubscribeEvent
    public void out(PlayerEvent.PlayerLoggedOutEvent e) { SENT.remove(e.getEntity().getUUID()); zaia.bench.PlayerStash.forget(e.getEntity().getUUID()); }
}

package zaia.vats;

import com.mojang.brigadier.CommandDispatcher;
import net.minecraft.commands.CommandSourceStack;
import net.minecraft.commands.Commands;
import net.minecraft.commands.arguments.EntityArgument;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.core.Direction;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.common.capabilities.ICapabilitySerializable;
import net.minecraftforge.common.util.LazyOptional;
import net.minecraftforge.event.AttachCapabilitiesEvent;
import net.minecraftforge.event.RegisterCommandsEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import org.jetbrains.annotations.NotNull;
import org.jetbrains.annotations.Nullable;

public class SpecialEvents {
    static final ResourceLocation KEY = new ResourceLocation("specialvats", "special");

    static class Provider implements ICapabilitySerializable<CompoundTag> {
        final SpecialData d = new SpecialData();
        final LazyOptional<SpecialData> opt = LazyOptional.of(() -> d);
        @Override public <T> @NotNull LazyOptional<T> getCapability(@NotNull Capability<T> cap, @Nullable Direction side) {
            return cap == SpecialData.CAP ? opt.cast() : LazyOptional.empty();
        }
        @Override public CompoundTag serializeNBT() { return d.save(); }
        @Override public void deserializeNBT(CompoundTag t) { d.load(t); }
    }

    @SubscribeEvent
    public void attach(AttachCapabilitiesEvent<Entity> e) {
        if (e.getObject() instanceof Player) e.addCapability(KEY, new Provider());
    }

    @SubscribeEvent
    public void clone(PlayerEvent.Clone e) {
        e.getOriginal().reviveCaps();
        SpecialData a = SpecialData.of(e.getOriginal()), b = SpecialData.of(e.getEntity());
        if (a != null && b != null) { b.copyFrom(a); }   // RAD survives death: only RadAway removes it
        e.getOriginal().invalidateCaps();
    }

    private static void push(Player p) {
        if (!(p instanceof ServerPlayer sp)) return;
        SpecialData d = SpecialData.of(sp);
        if (d == null) return;
        Progress.apply(sp);
        Net.sync(sp, !d.locked);   // not confirmed yet -> (re)open the setup screen
    }

    @SubscribeEvent public void login(PlayerEvent.PlayerLoggedInEvent e) { push(e.getEntity()); }
    @SubscribeEvent public void respawn(PlayerEvent.PlayerRespawnEvent e) {
        push(e.getEntity());
        if (e.getEntity() instanceof ServerPlayer sp) sp.setHealth(sp.getMaxHealth());
    }
    @SubscribeEvent public void dim(PlayerEvent.PlayerChangedDimensionEvent e) { push(e.getEntity()); }

    @SubscribeEvent
    public void commands(RegisterCommandsEvent e) {
        CommandDispatcher<CommandSourceStack> d = e.getDispatcher();
        d.register(Commands.literal("special")
                .then(Commands.literal("show").executes(c -> {
                    ServerPlayer p = c.getSource().getPlayerOrException();
                    SpecialData s = SpecialData.of(p);
                    StringBuilder sb = new StringBuilder();
                    for (Special x : Special.values()) sb.append(x.letter()).append('=').append(s.eff(x)).append(' ');
                    sb.append(s.locked ? "(locked)" : "(not confirmed)");
                    c.getSource().sendSuccess(() -> Component.literal(sb.toString()), false);
                    return 1;
                }))
                .then(Commands.literal("addxp").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player())
                                .then(Commands.argument("amount", com.mojang.brigadier.arguments.IntegerArgumentType.integer(1, 100000)).executes(c -> {
                                    ServerPlayer p = EntityArgument.getPlayer(c, "player");
                                    Progress.addXp(p, com.mojang.brigadier.arguments.IntegerArgumentType.getInteger(c, "amount"));
                                    return 1;
                                }))))
                .then(Commands.literal("reset").requires(s -> s.hasPermission(2))
                        .then(Commands.argument("player", EntityArgument.player()).executes(c -> {
                            ServerPlayer p = EntityArgument.getPlayer(c, "player");
                            SpecialData s = SpecialData.of(p);
                            if (s != null) { s.reset(); Net.sync(p, true); }
                            c.getSource().sendSuccess(() -> Component.literal("SPECIAL reset: " + p.getName().getString()), true);
                            return 1;
                        }))));
    }
}

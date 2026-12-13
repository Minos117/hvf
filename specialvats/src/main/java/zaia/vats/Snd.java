package zaia.vats;

import net.minecraft.resources.ResourceLocation;
import net.minecraft.sounds.SoundEvent;
import net.minecraftforge.registries.DeferredRegister;
import net.minecraftforge.registries.ForgeRegistries;
import net.minecraftforge.registries.RegistryObject;

/** The mod's own synthesized VATS sounds (assets/specialvats/sounds/*.ogg). */
public final class Snd {
    public static final DeferredRegister<SoundEvent> S = DeferredRegister.create(ForgeRegistries.SOUND_EVENTS, "specialvats");
    private static RegistryObject<SoundEvent> r(String n) { return S.register(n, () -> SoundEvent.createVariableRangeEvent(new ResourceLocation("specialvats", n))); }
    public static final RegistryObject<SoundEvent> ENTER = r("vats_enter"), LOCK = r("vats_lock"), QUEUE = r("vats_queue"),
            REMOVE = r("vats_remove"), CONFIRM = r("vats_confirm"), STEP = r("vats_step"), EXIT = r("vats_exit");
}

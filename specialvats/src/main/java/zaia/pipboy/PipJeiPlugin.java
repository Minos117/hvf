package zaia.pipboy;

import mezz.jei.api.IModPlugin;
import mezz.jei.api.JeiPlugin;
import mezz.jei.api.runtime.IJeiRuntime;
import net.minecraft.resources.ResourceLocation;

/** only loaded by JEI itself: hands the JEI runtime to the Pip-Boy recipe browser */
@JeiPlugin
public class PipJeiPlugin implements IModPlugin {
    @Override public ResourceLocation getPluginUid() { return new ResourceLocation("pipboy", "recipes"); }
    @Override public void onRuntimeAvailable(IJeiRuntime r) { JeiBridge.rt = r; }
    @Override public void onRuntimeUnavailable() { JeiBridge.rt = null; }
}

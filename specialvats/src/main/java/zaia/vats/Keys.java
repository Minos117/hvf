package zaia.vats;

import net.minecraft.client.KeyMapping;
import org.lwjgl.glfw.GLFW;

public final class Keys {
    public static final KeyMapping PERKS = new KeyMapping("key.specialvats.perks", GLFW.GLFW_KEY_K, "key.categories.specialvats");
    public static final KeyMapping VATS = new KeyMapping("key.specialvats.vats", GLFW.GLFW_KEY_V, "key.categories.specialvats");
    public static final KeyMapping CONFIRM = new KeyMapping("key.specialvats.confirm", GLFW.GLFW_KEY_ENTER, "key.categories.specialvats");
}

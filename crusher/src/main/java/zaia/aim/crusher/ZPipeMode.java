package zaia.aim.crusher;

import net.minecraft.util.StringRepresentable;

/** What one side of a pipe does. NONE = nothing attached, CONN = connected (pipe, or inventory that gets items delivered), PULL = takes items out of the inventory (extractor), OFF = switched off with the wrench. */
public enum ZPipeMode implements StringRepresentable {
    NONE("none"), CONN("conn"), PULL("pull"), PUSH("push"), OFF("off");

    private final String id;
    ZPipeMode(String id) { this.id = id; }
    @Override public String getSerializedName() { return id; }
}

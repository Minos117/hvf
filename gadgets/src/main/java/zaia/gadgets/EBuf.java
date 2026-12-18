package zaia.gadgets;

import net.minecraftforge.energy.IEnergyStorage;

/** tiny energy buffer: input-only (charger) or output-only (generator) */
public class EBuf implements IEnergyStorage {
    public int e;
    public final int cap, in, out;

    public EBuf(int cap, int in, int out) { this.cap = cap; this.in = in; this.out = out; }

    @Override public int receiveEnergy(int m, boolean sim) { int ok = Math.min(Math.min(m, in), cap - e); if (ok <= 0) return 0; if (!sim) e += ok; return ok; }
    @Override public int extractEnergy(int m, boolean sim) { int ok = Math.min(Math.min(m, out), e); if (ok <= 0) return 0; if (!sim) e -= ok; return ok; }
    @Override public int getEnergyStored() { return e; }
    @Override public int getMaxEnergyStored() { return cap; }
    @Override public boolean canExtract() { return out > 0; }
    @Override public boolean canReceive() { return in > 0; }
}

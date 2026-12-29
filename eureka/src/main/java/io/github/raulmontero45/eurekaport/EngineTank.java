package io.github.raulmontero45.eurekaport;

import java.util.function.IntSupplier;
import java.util.function.Predicate;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraftforge.fluids.Fluid;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.FluidStack;

/** A tank for addons' engines, such as the water of a steam engine. Translated from Eureka's EngineTank (Apache-2.0). */
public final class EngineTank {

    private final IntSupplier capacity;
    private final Predicate<Fluid> accepts;
    private final Runnable changed;
    private Fluid fluid;
    private int amount;

    /** @param changed runs when the content changes, for example {@code this::markDirty} */
    public EngineTank(IntSupplier capacity, Predicate<Fluid> accepts, Runnable changed) {
        this.capacity = capacity;
        this.accepts = accepts;
        this.changed = changed;
    }

    /** Null if it is empty. */
    public Fluid getFluid() { return fluid; }
    public int getAmount() { return amount; }
    public int getCapacity() { return Math.max(0, capacity.getAsInt()); }
    public boolean isEmpty() { return amount <= 0 || fluid == null; }
    public boolean isValid(Fluid fluid) { return fluid != null && accepts.test(fluid); }
    FluidStack getContent() { return isEmpty() ? null : new FluidStack(fluid, amount); }

    /** Returns how much of it fits. */
    public int fill(Fluid with, int millibuckets, boolean really) {
        if (millibuckets <= 0 || !isValid(with) || !isEmpty() && fluid != with) return 0;
        int filled = Math.max(0, Math.min(millibuckets, getCapacity() - amount));
        if (really && filled > 0) {
            fluid = with;
            amount += filled;
            changed.run();
        }
        return filled;
    }

    /** Returns how much there was, up to this amount. */
    public int drain(int millibuckets, boolean really) {
        if (isEmpty() || millibuckets <= 0) return 0;
        int drained = Math.min(millibuckets, amount);
        if (really) {
            setContent(fluid, amount - drained);
            changed.run();
        }
        return drained;
    }

    public void setContent(Fluid fluid, int millibuckets) {
        this.fluid = millibuckets <= 0 ? null : fluid;
        amount = fluid == null ? 0 : Math.max(0, millibuckets);
    }

    public void save(NBTTagCompound tag, String key) {
        NBTTagCompound saved = new NBTTagCompound();
        if (!isEmpty()) saved.setString("Fluid", FluidRegistry.getFluidName(fluid));
        saved.setInteger("Amount", amount);
        tag.setTag(key, saved);
    }

    public void load(NBTTagCompound tag, String key) {
        NBTTagCompound saved = tag.getCompoundTag(key);
        setContent(FluidRegistry.getFluid(saved.getString("Fluid")), saved.getInteger("Amount"));
    }
}

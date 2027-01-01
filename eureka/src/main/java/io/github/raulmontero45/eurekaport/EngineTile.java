package io.github.raulmontero45.eurekaport;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.ISidedInventory;
import net.minecraft.inventory.ItemStackHelper;
import net.minecraft.item.ItemStack;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.network.NetworkManager;
import net.minecraft.network.play.server.SPacketUpdateTileEntity;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.tileentity.TileEntityFurnace;
import net.minecraft.util.EnumFacing;
import net.minecraft.util.ITickable;
import net.minecraft.util.NonNullList;
import net.minecraft.util.text.ITextComponent;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraftforge.common.capabilities.Capability;
import net.minecraftforge.fluids.FluidStack;
import net.minecraftforge.fluids.FluidUtil;
import net.minecraftforge.fluids.capability.CapabilityFluidHandler;
import net.minecraftforge.fluids.capability.FluidTankProperties;
import net.minecraftforge.fluids.capability.IFluidHandler;
import net.minecraftforge.fluids.capability.IFluidTankProperties;
import net.minecraftforge.items.CapabilityItemHandler;
import net.minecraftforge.items.wrapper.SidedInvWrapper;

/**
 * Burns fuel into heat, and turns heat into power for the ship. Translated from Eureka's EngineBlockEntity (Apache-2.0). Other mods can extend it.
 */
public class EngineTile extends TileEntity implements ITickable, ISidedInventory, IFluidHandler {

    private final NonNullList<ItemStack> items = NonNullList.withSize(1, ItemStack.EMPTY);
    private int heatLevel;
    private int fuelLeft;
    private int fuelTotal;
    private int lastFuelValue = 1600;
    private float heat;
    /** Part of a tick that liquid fuel didn't add up to yet. */
    private float fluidFuelRemainder;

    /** For other mods' engines. */
    protected EngineStats getStats() { return EngineStats.DEFAULT; }

    /** Tanks that pipes can fill. The menu shows the first on the left and the second on the right. Save them yourself. */
    public List<EngineTank> getTanks() { return List.of(); }

    /** Whether it may burn fuel in this tick, for example only with water. */
    protected boolean canBurn() { return true; }

    /** Runs for every tick of fuel that burns. */
    protected void onBurnTick() { }

    public int getHeatLevel() { return heatLevel; }
    public int getFuelLeft() { return fuelLeft; }
    public int getFuelTotal() { return fuelTotal; }
    public float getHeat() { return heat; }

    @Override
    public void update() {
        if (world.isRemote) return;
        float maxEffectiveFuel = 100 - EurekaConfig.engineHeatGain;
        boolean powered = world.isBlockPowered(pos);
        if (powered && EurekaConfig.engineRedstoneBehaviorPause) return;
        // A redstone signal stops the feeding
        if (!powered && canBurn()) {
            if (fuelLeft > 0) {
                boolean heating = heat <= maxEffectiveFuel;
                if (heating || !EurekaConfig.engineFuelSaving) {
                    fuelLeft--;
                    onBurnTick();
                }
                if (heating) heat += (100 * EurekaConfig.engineHeatChangeExponent - heat * EurekaConfig.engineHeatChangeExponent + 1) * EurekaConfig.engineHeatGain * getStats().heatGainMultiplier();
                if (!items.get(0).isEmpty() && lastFuelValue <= EurekaConfig.engineMinCapacity - fuelLeft) consumeFuel();
            } else {
                consumeFuel();
            }
        }
        int level = Math.min((int) Math.ceil(heat * 4 / 100), 4);
        if (level != heatLevel) {
            heatLevel = level;
            world.notifyBlockUpdate(pos, world.getBlockState(pos), world.getBlockState(pos), 3);
            world.checkLight(pos);
        }
        if (heat <= 0) return;
        EurekaControl control = Helms.controlAt(world, pos);
        if (control != null) {
            // Full power already a bit below full heat, so that the speed doesn't flicker
            applyPower(control, heat < maxEffectiveFuel ? heat / 100 : 1);
        }
        heat = Math.max(heat - (heat * EurekaConfig.engineHeatChangeExponent + 1) * EurekaConfig.engineHeatLoss, 0);
        // The world only saves what it is told has changed
        if (world.getTotalWorldTime() % 20 == 0) markDirty();
    }

    /** Gives this engine's power to the ship, every tick in which the engine has heat. {@code effectiveHeat} goes from 0 to 1. */
    protected void applyPower(EurekaControl control, double effectiveHeat) {
        double power = getStats().powerMultiplier();
        control.addPower((EurekaConfig.enginePowerLinearMin + (EurekaConfig.enginePowerLinear - EurekaConfig.enginePowerLinearMin) * effectiveHeat) * power,
            (EurekaConfig.enginePowerAngularMin + (EurekaConfig.enginePowerAngular - EurekaConfig.enginePowerAngularMin) * effectiveHeat) * power);
    }

    private void consumeFuel() {
        ItemStack fuel = items.get(0);
        int value = (int) (TileEntityFurnace.getItemBurnTime(fuel) * EurekaConfig.engineFuelMultiplier * getStats().fuelMultiplier());
        if (value <= 0) return;
        lastFuelValue = value;
        // Wait until there is room for it
        if (fuelLeft > 0 && value > EurekaConfig.engineMinCapacity - fuelLeft) return;
        fuelLeft += value;
        fuelTotal = Math.max(value, EurekaConfig.engineMinCapacity);
        // Lava leaves its bucket
        if (fuel.getItem().hasContainerItem(fuel)) items.set(0, fuel.getItem().getContainerItem(fuel));
        else fuel.shrink(1);
        markDirty();
    }

    // Saving, and telling players how hot it is

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound tag) {
        ItemStackHelper.saveAllItems(tag, items);
        tag.setInteger("FuelLeft", fuelLeft);
        tag.setInteger("PrevFuelTotal", fuelTotal);
        tag.setFloat("Heat", heat);
        tag.setInteger("HeatLevel", heatLevel);
        return super.writeToNBT(tag);
    }

    @Override
    public void readFromNBT(NBTTagCompound tag) {
        super.readFromNBT(tag);
        items.set(0, ItemStack.EMPTY);
        ItemStackHelper.loadAllItems(tag, items);
        fuelLeft = tag.getInteger("FuelLeft");
        fuelTotal = tag.getInteger("PrevFuelTotal");
        heat = tag.getFloat("Heat");
        heatLevel = Math.max(0, Math.min(4, tag.getInteger("HeatLevel")));
    }

    @Override public NBTTagCompound getUpdateTag() { return writeToNBT(new NBTTagCompound()); }
    @Override public SPacketUpdateTileEntity getUpdatePacket() { return new SPacketUpdateTileEntity(pos, 0, getUpdateTag()); }

    @Override
    public void onDataPacket(NetworkManager connection, SPacketUpdateTileEntity packet) {
        readFromNBT(packet.getNbtCompound());
        world.markBlockRangeForRenderUpdate(pos, pos);
        world.checkLight(pos);
    }

    // Items: hoppers may fill it from everywhere but below, and take empty buckets out from below

    static boolean isFuel(ItemStack stack) { return TileEntityFurnace.getItemBurnTime(stack) > 0; }

    @Override public int getSizeInventory() { return 1; }
    @Override public boolean isEmpty() { return items.get(0).isEmpty(); }
    @Override public ItemStack getStackInSlot(int slot) { return items.get(slot); }
    @Override public ItemStack decrStackSize(int slot, int count) { return ItemStackHelper.getAndSplit(items, slot, count); }
    @Override public ItemStack removeStackFromSlot(int slot) { return ItemStackHelper.getAndRemove(items, slot); }
    @Override public void setInventorySlotContents(int slot, ItemStack stack) { items.set(slot, stack); }
    @Override public int getInventoryStackLimit() { return 64; }
    @Override public boolean isUsableByPlayer(EntityPlayer player) { return world.getTileEntity(pos) == this && player.getDistanceSq(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64; }
    @Override public void openInventory(EntityPlayer player) { }
    @Override public void closeInventory(EntityPlayer player) { }
    @Override public boolean isItemValidForSlot(int slot, ItemStack stack) { return isFuel(stack); }
    @Override public int[] getSlotsForFace(EnumFacing side) { return new int[] {0}; }
    @Override public boolean canInsertItem(int slot, ItemStack stack, EnumFacing side) { return side != EnumFacing.DOWN && isFuel(stack); }
    @Override public boolean canExtractItem(int slot, ItemStack stack, EnumFacing side) { return side == EnumFacing.DOWN && !isFuel(stack); }
    @Override public int getField(int id) { return 0; }
    @Override public void setField(int id, int value) { }
    @Override public int getFieldCount() { return 0; }
    @Override public void clear() { items.set(0, ItemStack.EMPTY); }
    @Override public String getName() { return "eurekaport.engine"; }
    @Override public boolean hasCustomName() { return false; }
    @Override public ITextComponent getDisplayName() { return new TextComponentTranslation("eurekaport.engine"); }

    // Liquid fuel from other mods' pipes burns as long as a bucket of it would

    private float ticksPerMillibucket(FluidStack fluid) {
        ItemStack bucket = FluidUtil.getFilledBucket(new FluidStack(fluid.getFluid(), 1000));
        return bucket.isEmpty() ? 0 : TileEntityFurnace.getItemBurnTime(bucket) / 1000F * EurekaConfig.engineFuelMultiplier * getStats().fuelMultiplier();
    }

    @Override
    public int fill(FluidStack fluid, boolean really) {
        if (fluid == null || fluid.amount <= 0 || fluid.tag != null) return 0;
        float perMillibucket = ticksPerMillibucket(fluid);
        int burned = perMillibucket <= 0 ? 0 : burn(fluid, perMillibucket, really);
        if (burned > 0) return burned;
        for (EngineTank tank : getTanks()) {
            int filled = tank.fill(fluid.getFluid(), fluid.amount, really);
            if (filled > 0) return filled;
        }
        return 0;
    }

    private int burn(FluidStack fluid, float perMillibucket, boolean really) {
        // Room for something in any case once it is empty, even for very strong fuels
        int room = Math.max(EurekaConfig.engineMinCapacity - fuelLeft, fuelLeft <= 0 ? (int) Math.ceil(perMillibucket) : 0);
        int taken = Math.max(0, Math.min(fluid.amount, (int) (room / perMillibucket)));
        if (taken == 0 || !really) return taken;
        float ticks = taken * perMillibucket + fluidFuelRemainder;
        fluidFuelRemainder = ticks - (int) ticks;
        fuelLeft += (int) ticks;
        fuelTotal = Math.max(fuelLeft, EurekaConfig.engineMinCapacity);
        markDirty();
        return taken;
    }

    @Override public FluidStack drain(FluidStack fluid, boolean really) { return null; }
    @Override public FluidStack drain(int amount, boolean really) { return null; }

    @Override
    public IFluidTankProperties[] getTankProperties() {
        List<IFluidTankProperties> all = new ArrayList<>(List.of(fuelIntake));
        for (EngineTank tank : getTanks()) all.add(new FluidTankProperties(tank.getContent(), tank.getCapacity(), true, false) {
            @Override public boolean canFillFluidType(FluidStack fluid) { return fluid != null && fluid.tag == null && tank.isValid(fluid.getFluid()); }
        });
        return all.toArray(new IFluidTankProperties[0]);
    }

    private final IFluidTankProperties fuelIntake = new FluidTankProperties(null, 1000, true, false) {
        @Override public boolean canFillFluidType(FluidStack fluid) { return fluid != null && fluid.tag == null && ticksPerMillibucket(fluid) > 0; }
    };

    @Override
    public boolean hasCapability(Capability<?> capability, EnumFacing side) {
        return capability == CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY || capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY || super.hasCapability(capability, side);
    }

    @Override
    public <T> T getCapability(Capability<T> capability, EnumFacing side) {
        if (capability == CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY) return CapabilityFluidHandler.FLUID_HANDLER_CAPABILITY.cast(this);
        if (capability == CapabilityItemHandler.ITEM_HANDLER_CAPABILITY) {
            return CapabilityItemHandler.ITEM_HANDLER_CAPABILITY.cast(new SidedInvWrapper(this, side == null ? EnumFacing.UP : side));
        }
        return super.getCapability(capability, side);
    }
}

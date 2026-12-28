package io.github.raulmontero45.eurekaport;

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
 * Burns fuel into heat, and turns heat into power for the ship. Translated from Eureka's EngineBlockEntity (Apache-2.0), with
 * the default values of its settings, and without the parts that only other mods' engines use.
 */
public final class EngineTile extends TileEntity implements ITickable, ISidedInventory, IFluidHandler {

    private static final float HEAT_GAIN = 0.03F;
    private static final float HEAT_LOSS = 0.01F;
    private static final float HEAT_CHANGE_EXPONENT = 0.1F;
    private static final int MIN_CAPACITY = 2000;
    private static final float FUEL_MULTIPLIER = 2;
    private static final float MAX_EFFECTIVE_FUEL = 100 - HEAT_GAIN;

    private final NonNullList<ItemStack> items = NonNullList.withSize(1, ItemStack.EMPTY);
    private int heatLevel;
    private int fuelLeft;
    private int fuelTotal;
    private int lastFuelValue = 1600;
    private float heat;
    /** Part of a tick that liquid fuel didn't add up to yet. */
    private float fluidFuelRemainder;

    public int getHeatLevel() { return heatLevel; }
    public int getFuelLeft() { return fuelLeft; }
    public int getFuelTotal() { return fuelTotal; }
    public float getHeat() { return heat; }

    @Override
    public void update() {
        if (world.isRemote) return;
        // A redstone signal stops the feeding
        if (!world.isBlockPowered(pos)) {
            if (fuelLeft > 0) {
                fuelLeft--;
                if (heat <= MAX_EFFECTIVE_FUEL) heat += (100 * HEAT_CHANGE_EXPONENT - heat * HEAT_CHANGE_EXPONENT + 1) * HEAT_GAIN;
                if (!items.get(0).isEmpty() && lastFuelValue <= MIN_CAPACITY - fuelLeft) consumeFuel();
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
            double share = heat < MAX_EFFECTIVE_FUEL ? heat / 100 : 1;
            control.addPower(EurekaControl.ENGINE_POWER_LINEAR_MIN + (EurekaControl.ENGINE_POWER_LINEAR - EurekaControl.ENGINE_POWER_LINEAR_MIN) * share,
                EurekaControl.ENGINE_POWER_ANGULAR_MIN + (EurekaControl.ENGINE_POWER_ANGULAR - EurekaControl.ENGINE_POWER_ANGULAR_MIN) * share);
        }
        heat = Math.max(heat - (heat * HEAT_CHANGE_EXPONENT + 1) * HEAT_LOSS, 0);
        // The world only saves what it is told has changed
        if (world.getTotalWorldTime() % 20 == 0) markDirty();
    }

    private void consumeFuel() {
        ItemStack fuel = items.get(0);
        int value = (int) (TileEntityFurnace.getItemBurnTime(fuel) * FUEL_MULTIPLIER);
        if (value <= 0) return;
        lastFuelValue = value;
        // Wait until there is room for it
        if (fuelLeft > 0 && value > MIN_CAPACITY - fuelLeft) return;
        fuelLeft += value;
        fuelTotal = Math.max(value, MIN_CAPACITY);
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

    @Override
    public int fill(FluidStack fluid, boolean really) {
        if (fluid == null || fluid.amount <= 0) return 0;
        ItemStack bucket = FluidUtil.getFilledBucket(new FluidStack(fluid.getFluid(), 1000));
        float perMillibucket = bucket.isEmpty() ? 0 : TileEntityFurnace.getItemBurnTime(bucket) / 1000F * FUEL_MULTIPLIER;
        if (perMillibucket <= 0) return 0;
        // Room for something in any case once it is empty, even for very strong fuels
        int room = Math.max(MIN_CAPACITY - fuelLeft, fuelLeft <= 0 ? (int) Math.ceil(perMillibucket) : 0);
        int taken = Math.max(0, Math.min(fluid.amount, (int) (room / perMillibucket)));
        if (taken == 0 || !really) return taken;
        float ticks = taken * perMillibucket + fluidFuelRemainder;
        fluidFuelRemainder = ticks - (int) ticks;
        fuelLeft += (int) ticks;
        fuelTotal = Math.max(fuelLeft, MIN_CAPACITY);
        markDirty();
        return taken;
    }

    @Override public FluidStack drain(FluidStack fluid, boolean really) { return null; }
    @Override public FluidStack drain(int amount, boolean really) { return null; }
    @Override public IFluidTankProperties[] getTankProperties() { return new IFluidTankProperties[] {new FluidTankProperties(null, 1000, true, false)}; }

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

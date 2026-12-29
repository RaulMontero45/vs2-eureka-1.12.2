package io.github.raulmontero45.eurekaport;

import java.util.Map;
import net.minecraftforge.fluids.FluidRegistry;
import net.minecraftforge.fluids.Fluid;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.entity.player.InventoryPlayer;
import net.minecraft.init.Items;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IContainerListener;
import net.minecraft.inventory.IInventory;
import net.minecraft.inventory.Slot;
import net.minecraft.item.ItemStack;

/** The engine's menu, with one place for fuel. From Eureka's EngineScreenMenu (Apache-2.0). */
public final class EngineMenu extends Container {

    private final EngineTile engine;
    /**
     * Heat level, then what is left of the fuel and how much it was, both in two halves because the game sends 16 bits. Then the
     * liquid, amount and capacity of two tanks.
     */
    private final int[] shown = new int[15];

    EngineMenu(InventoryPlayer inventory, EngineTile engine) {
        this.engine = engine;
        addSlotToContainer(new FuelSlot(engine));
        for (int row = 0; row < 3; row++) for (int i = 0; i < 9; i++) addSlotToContainer(new Slot(inventory, i + row * 9 + 9, 8 + i * 18, 84 + row * 18));
        for (int i = 0; i < 9; i++) addSlotToContainer(new Slot(inventory, i, 8 + i * 18, 142));
    }

    public int getHeatLevel() { return shown[0]; }
    public int getFuelLeft() { return wide(1); }
    public int getFuelTotal() { return wide(3); }
    /** Tank 0 is on the left and 1 on the right. Null if it is empty. */
    public Fluid getTankFluid(int tank) {
        for (Map.Entry<Fluid, Integer> entry : FluidRegistry.getRegisteredFluidIDs().entrySet()) if (entry.getValue() == shown[5 + tank * 5]) return entry.getKey();
        return null;
    }
    public int getTankAmount(int tank) { return wide(6 + tank * 5); }
    public int getTankCapacity(int tank) { return wide(8 + tank * 5); }
    private int wide(int id) { return shown[id + 1] << 16 | shown[id] & 0xFFFF; }

    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        int[] now = new int[shown.length];
        now[0] = engine.getHeatLevel();
        split(now, 1, engine.getFuelLeft());
        split(now, 3, engine.getFuelTotal());
        for (int i = 0; i < Math.min(2, engine.getTanks().size()); i++) {
            EngineTank tank = engine.getTanks().get(i);
            now[5 + i * 5] = tank.isEmpty() ? 0 : FluidRegistry.getRegisteredFluidIDs().getOrDefault(tank.getFluid(), 0);
            split(now, 6 + i * 5, tank.getAmount());
            split(now, 8 + i * 5, tank.getCapacity());
        }
        for (int i = 0; i < now.length; i++) {
            if (now[i] != shown[i]) for (IContainerListener listener : listeners) listener.sendWindowProperty(this, i, now[i]);
            shown[i] = now[i];
        }
    }

    private static void split(int[] into, int id, int value) {
        into[id] = value & 0xFFFF;
        into[id + 1] = value >> 16;
    }

    @Override public void updateProgressBar(int id, int value) { shown[id] = value; }
    @Override public boolean canInteractWith(EntityPlayer player) { return engine.isUsableByPlayer(player); }

    @Override
    public ItemStack transferStackInSlot(EntityPlayer player, int index) {
        Slot slot = inventorySlots.get(index);
        if (slot == null || !slot.getHasStack()) return ItemStack.EMPTY;
        ItemStack stack = slot.getStack();
        ItemStack before = stack.copy();
        if (index == 0 ? !mergeItemStack(stack, 1, 37, true) : !mergeItemStack(stack, 0, 1, false)) return ItemStack.EMPTY;
        if (stack.isEmpty()) slot.putStack(ItemStack.EMPTY); else slot.onSlotChanged();
        if (stack.getCount() == before.getCount()) return ItemStack.EMPTY;
        slot.onTake(player, stack);
        return before;
    }

    private static final class FuelSlot extends Slot {
        FuelSlot(IInventory engine) { super(engine, 0, 80, 57); }
        @Override public boolean isItemValid(ItemStack stack) { return EngineTile.isFuel(stack) || stack.getItem() == Items.BUCKET; }
        @Override public int getItemStackLimit(ItemStack stack) { return stack.getItem() == Items.BUCKET ? 1 : super.getItemStackLimit(stack); }
    }
}

package io.github.raulmontero45.eurekaport;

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
    /** Heat level, then what is left of the fuel and how much it was, both in two halves because the game sends 16 bits. */
    private final int[] shown = new int[5];

    EngineMenu(InventoryPlayer inventory, EngineTile engine) {
        this.engine = engine;
        addSlotToContainer(new FuelSlot(engine));
        for (int row = 0; row < 3; row++) for (int i = 0; i < 9; i++) addSlotToContainer(new Slot(inventory, i + row * 9 + 9, 8 + i * 18, 84 + row * 18));
        for (int i = 0; i < 9; i++) addSlotToContainer(new Slot(inventory, i, 8 + i * 18, 142));
    }

    public int getHeatLevel() { return shown[0]; }
    public int getFuelLeft() { return shown[2] << 16 | shown[1] & 0xFFFF; }
    public int getFuelTotal() { return shown[4] << 16 | shown[3] & 0xFFFF; }

    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        int[] now = {engine.getHeatLevel(), engine.getFuelLeft() & 0xFFFF, engine.getFuelLeft() >> 16, engine.getFuelTotal() & 0xFFFF, engine.getFuelTotal() >> 16};
        for (int i = 0; i < now.length; i++) {
            if (now[i] != shown[i]) for (IContainerListener listener : listeners) listener.sendWindowProperty(this, i, now[i]);
            shown[i] = now[i];
        }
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

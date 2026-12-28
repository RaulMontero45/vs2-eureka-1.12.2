package io.github.raulmontero45.eurekaport;

import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.inventory.Container;
import net.minecraft.inventory.IContainerListener;
import net.minecraft.util.math.BlockPos;

/** The server's side of the helm's menu. From Eureka's ShipHelmScreenMenu (Apache-2.0). */
public final class HelmMenu extends Container {

    public static final int ASSEMBLE = 0;
    public static final int ALIGN = 1;
    public static final int DISASSEMBLE = 3;

    private final HelmTile helm;
    private int aligning;

    HelmMenu(HelmTile helm) { this.helm = helm; }

    public BlockPos getHelm() { return helm.getPos(); }

    /** Also known to the player's side. */
    public boolean isAligning() { return aligning != 0; }

    @Override
    public boolean enchantItem(EntityPlayer player, int button) {
        if (player.world.isRemote) return false;
        switch (button) {
            case ASSEMBLE -> helm.assemble(player);
            case ALIGN -> helm.align();
            case DISASSEMBLE -> {
                if (!EurekaConfig.allowDisassembly) return false;
                helm.disassemble(player);
            }
            default -> {
                return false;
            }
        }
        return true;
    }

    @Override
    public void detectAndSendChanges() {
        super.detectAndSendChanges();
        EurekaControl control = helm.control();
        int now = control != null && control.aligning ? 1 : 0;
        if (now != aligning) for (IContainerListener listener : listeners) listener.sendWindowProperty(this, 0, now);
        aligning = now;
    }

    @Override public void updateProgressBar(int id, int value) { aligning = value; }

    /** Closes when the helm goes, also to the other place when it becomes part of a ship. */
    @Override
    public boolean canInteractWith(EntityPlayer player) {
        BlockPos pos = helm.getPos();
        return player.world.getTileEntity(pos) == helm && player.getDistanceSq(pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5) <= 64;
    }
}

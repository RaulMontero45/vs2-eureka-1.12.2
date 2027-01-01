package io.github.raulmontero45.eurekaport;

import io.github.raulmontero45.vs2port.VS2Port;
import io.github.raulmontero45.vs2port.api.ShipApi;
import net.minecraft.block.state.IBlockState;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.ITickable;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.text.TextComponentString;
import net.minecraft.util.text.TextComponentTranslation;
import net.minecraft.world.World;
import org.valkyrienskies.core.api.ships.Ship;

/** What the buttons of the helm's menu do. Translated from Eureka's ShipHelmBlockEntity (Apache-2.0). */
public final class HelmTile extends TileEntity implements ITickable {

    /** Waits for the ship to be straight. Null if nobody wants it to become blocks. */
    private EntityPlayer disassembler;

    EurekaControl control() { return Helms.controlAt(world, pos); }

    @Override
    public void update() {
        if (world.isRemote || disassembler == null) return;
        EurekaControl control = control();
        if (control == null || !control.disassembling) disassembler = null;
        else if (control.canDisassemble(ShipApi.shipAt(world, pos).getTransform().getPositionInWorld())) finish(control);
    }

    void assemble(EntityPlayer player) {
        if (ShipApi.shipAt(world, pos) != null) return;
        try {
            var blocks = ShipBlocks.connectedTo(world, pos);
            if (blocks == null) player.sendStatusMessage(new TextComponentTranslation("eurekaport.helm.too_big", EurekaConfig.maxShipBlocks), true);
            else ShipApi.makeShip(world, blocks);
        } catch (IllegalArgumentException refused) {
            player.sendStatusMessage(new TextComponentString(refused.getMessage()), true);
        } catch (RuntimeException | LinkageError e) {
            // Such as an addon that fails. The server must not stop because of it
            VS2Port.LOGGER.error("The helm at {} failed", pos, e);
            player.sendStatusMessage(new TextComponentString("Something went wrong, see the log"), true);
        }
    }

    void align() {
        EurekaControl control = control();
        if (control == null) return;
        control.aligning = !control.aligning;
        // Who stops the turning doesn't want what comes after it either
        if (!control.aligning) control.disassembling = false;
    }

    void disassemble(EntityPlayer player) {
        EurekaControl control = control();
        if (control == null) return;
        control.aligning = true;
        control.disassembling = true;
        disassembler = player;
    }

    private void finish(EurekaControl control) {
        EntityPlayer player = disassembler;
        disassembler = null;
        control.aligning = false;
        control.disassembling = false;
        Ship ship = ShipApi.shipAt(world, pos);
        try {
            ShipApi.unmakeShip(world, ship);
        } catch (IllegalArgumentException refused) {
            player.sendStatusMessage(new TextComponentString(refused.getMessage()), true);
        } catch (RuntimeException | LinkageError e) {
            // Such as an addon that fails. The server must not stop because of it
            VS2Port.LOGGER.error("The helm at {} failed", pos, e);
            player.sendStatusMessage(new TextComponentString("Something went wrong, see the log"), true);
        }
    }

    /** Only another block makes a new one, not a turned helm. */
    @Override public boolean shouldRefresh(World world, BlockPos pos, IBlockState before, IBlockState after) { return before.getBlock() != after.getBlock(); }
}

package io.github.raulmontero45.vs2port.api;

import java.util.Map;
import java.util.Set;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import org.joml.Vector3dc;
import org.valkyrienskies.core.api.ships.ServerShip;

/** Hears when blocks become a ship or ground again. VS2's VSAssemblyEvents. A ship is null where the ground is meant. */
public interface AssemblyListener {

    /** @param data whatever is put in here reaches the other two methods */
    default void beforeCopy(WorldServer world, Vector3dc min, Vector3dc max, Vector3dc center, ServerShip from, Set<BlockPos> blocks, Map<String, NBTTagCompound> data) { }

    /** The new ship exists, but has no blocks yet. */
    default void beforePaste(WorldServer world, ServerShip from, ServerShip to, CopyableBlock.Centers centers, Map<String, NBTTagCompound> data) { }

    /** All blocks and block entities are in their new place. */
    default void afterPaste(WorldServer world, ServerShip from, ServerShip to, CopyableBlock.Centers centers, Map<String, NBTTagCompound> data) { }
}

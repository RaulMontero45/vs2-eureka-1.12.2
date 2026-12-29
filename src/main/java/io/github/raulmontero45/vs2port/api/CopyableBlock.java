package io.github.raulmontero45.vs2port.api;

import java.util.List;
import java.util.Map;
import net.minecraft.block.state.IBlockState;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import org.joml.Vector3dc;
import org.valkyrienskies.core.api.ships.ServerShip;

/**
 * For a block that remembers places or ships, and must learn the new ones when it becomes part of a ship or of the ground.
 * VS2's ICopyableBlock. The ground counts as ship -1.
 */
public interface CopyableBlock {

    /**
     * Before the blocks move.
     *
     * @param centers the middle of the blocks, by the number of their ship
     * @return what to give to onPaste and to the new block entity, or null for what the block entity saves
     */
    NBTTagCompound onCopy(WorldServer world, BlockPos pos, IBlockState state, TileEntity tile, List<ServerShip> ships, Map<Long, Vector3dc> centers);

    /**
     * When the block is about to be set in its new place. Changes to the tag reach the new block entity.
     *
     * @param newShips the new ship's number by the old one's
     * @param centers the old and the new middle of the blocks, by the number of their old ship
     * @param tag null if there is nothing to remember
     */
    void onPaste(WorldServer world, BlockPos pos, IBlockState state, Map<Long, Long> newShips, Map<Long, Centers> centers, NBTTagCompound tag);

    record Centers(Vector3dc before, Vector3dc after) { }
}

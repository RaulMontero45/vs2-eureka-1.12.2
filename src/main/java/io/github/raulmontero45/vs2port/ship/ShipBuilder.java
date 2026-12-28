package io.github.raulmontero45.vs2port.ship;

import java.util.ArrayList;
import java.util.List;
import net.minecraft.block.state.IBlockState;
import net.minecraft.init.Blocks;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.tileentity.TileEntity;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.WorldServer;
import org.joml.Vector3i;
import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.core.internal.world.VsiServerShipWorld;

/** Turns blocks into a ship by moving them to the far-away place where that ship's blocks are kept. */
public final class ShipBuilder {

    public static final int MAX_SIDE = 64;

    private ShipBuilder() { }

    /** Everything solid between the two corners, both included, becomes one ship. Returns null if there is nothing. */
    public static ServerShip build(VsiServerShipWorld ships, WorldServer world, BlockPos a, BlockPos b) {
        BlockPos min = new BlockPos(Math.min(a.getX(), b.getX()), Math.max(0, Math.min(a.getY(), b.getY())), Math.min(a.getZ(), b.getZ()));
        BlockPos max = new BlockPos(Math.max(a.getX(), b.getX()), Math.min(255, Math.max(a.getY(), b.getY())), Math.max(a.getZ(), b.getZ()));
        BlockPos size = max.subtract(min);
        if (Math.max(size.getX(), Math.max(size.getY(), size.getZ())) >= MAX_SIDE) {
            throw new IllegalArgumentException("A ship can be at most " + MAX_SIDE + " blocks long on each side");
        }
        List<BlockPos> blocks = new ArrayList<>();
        for (BlockPos pos : BlockPos.getAllInBox(min, max)) {
            IBlockState state = world.getBlockState(pos);
            if (!world.isAirBlock(pos) && !state.getMaterial().isLiquid()) blocks.add(pos.toImmutable());
        }
        if (blocks.isEmpty()) return null;

        BlockPos middle = min.add(size.getX() / 2, size.getY() / 2, size.getZ() / 2);
        ServerShip ship = ships.createNewShipAtBlock(
            new Vector3i(middle.getX(), middle.getY(), middle.getZ()), false, 1.0, ShipServer.dimensionId(world));
        Vector3i home = ship.getChunkClaim().getCenterBlockCoordinates(ShipServer.Y_RANGE, new Vector3i());
        move(world, blocks, new BlockPos(home.x, home.y, home.z).subtract(middle));
        return ship;
    }

    private static void move(WorldServer world, List<BlockPos> blocks, BlockPos offset) {
        List<IBlockState> states = new ArrayList<>();
        for (BlockPos pos : blocks) states.add(world.getBlockState(pos));

        boolean capturing = world.captureBlockSnapshots;
        boolean restoring = world.restoringBlockSnapshots;
        // These two stop blocks from reacting to being moved: a torch would check its wall, a shulker box would drop itself
        world.captureBlockSnapshots = true;
        world.restoringBlockSnapshots = true;
        try {
            // Copy everything before removing anything, so that nothing loses what it is attached to halfway
            for (int i = 0; i < blocks.size(); i++) {
                BlockPos from = blocks.get(i);
                BlockPos to = from.add(offset);
                world.getChunk(to).setBlockState(to, states.get(i));
                TileEntity tile = world.getTileEntity(from);
                if (tile == null) continue;
                NBTTagCompound data = tile.writeToNBT(new NBTTagCompound());
                data.setInteger("x", to.getX());
                data.setInteger("y", to.getY());
                data.setInteger("z", to.getZ());
                // Without its contents, the old chest has nothing to spill
                world.removeTileEntity(from);
                TileEntity copy = TileEntity.create(world, data);
                if (copy != null) world.setTileEntity(to, copy);
            }
            for (BlockPos from : blocks) world.getChunk(from).setBlockState(from, Blocks.AIR.getDefaultState());
        } finally {
            world.captureBlockSnapshots = capturing;
            world.restoringBlockSnapshots = restoring;
        }
        for (int i = 0; i < blocks.size(); i++) {
            BlockPos from = blocks.get(i);
            world.checkLight(from);
            world.notifyBlockUpdate(from, states.get(i), Blocks.AIR.getDefaultState(), 3);
            world.notifyNeighborsRespectDebug(from, Blocks.AIR, true);
        }
    }
}

package io.github.raulmontero45.vs2port.ship;

import io.github.raulmontero45.vs2port.VS2Config;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.valkyrienskies.core.api.ships.Ship;
import org.valkyrienskies.core.api.world.connectivity.ConnectionStatus;

/** The air in closed rooms of ships, which water of the world around the ship doesn't reach. From VS2's MixinEntity and MixinCamera. */
public final class SealedAir {

    private SealedAir() { }

    /** Whether no way leads from this place among a ship's blocks to the outside. */
    public static boolean isSealed(World world, BlockPos pos) {
        ConnectionStatus status = Ships.world(world) == null ? null : Ships.world(world).isIsolatedAir(pos.getX(), pos.getY(), pos.getZ(), ShipServer.dimensionId(world));
        return status == ConnectionStatus.DISCONNECTED || status == ConnectionStatus.UNKNOWN;
    }

    /** Every tick. */
    public static void update(Entity entity) {
        ((ShipRider) entity).vs2port$setSealed(VS2Config.isConnectivityEnabled(entity.world.isRemote) && isInside(entity));
    }

    private static boolean isInside(Entity entity) {
        World world = entity.world;
        // Slightly higher, because someone on deck can be a hair below the top of its blocks
        Vec3d feet = entity.getPositionVector().add(0, 0.01, 0);
        Long id = ShipRider.shipOf(entity);
        Ship own = id == null || Ships.of(world) == null ? null : Ships.of(world).getById(id);
        if (own != null) return isSealed(world, new BlockPos(Ships.transform(own.getWorldToShip(), feet)));
        AxisAlignedBB around = entity.getEntityBoundingBox().grow(1);
        for (Ship ship : Ships.touching(world, around)) if (isSealed(world, new BlockPos(Ships.transform(ship.getWorldToShip(), feet)))) return true;
        return false;
    }

    /** Whether this block of the world is in such a room. */
    public static boolean isInRoom(World world, BlockPos pos) {
        if (!VS2Config.isConnectivityEnabled(world.isRemote)) return false;
        for (Ship ship : Ships.touching(world, new AxisAlignedBB(pos))) {
            if (isSealed(world, new BlockPos(Ships.transform(ship.getWorldToShip(), new Vec3d(pos).add(0.5, 0.5, 0.5))))) return true;
        }
        return false;
    }
}

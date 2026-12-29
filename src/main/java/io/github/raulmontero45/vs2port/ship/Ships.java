package io.github.raulmontero45.vs2port.ship;

import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.client.ShipClient;
import java.util.Collections;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.joml.Matrix4dc;
import org.joml.Vector3d;
import org.joml.primitives.AABBd;
import org.valkyrienskies.core.api.ships.ClientShip;
import org.valkyrienskies.core.api.ships.QueryableShipData;
import org.valkyrienskies.core.api.ships.Ship;
import org.valkyrienskies.core.api.world.ShipWorld;

/** Finds ships and converts places, on both the server and the client. */
public final class Ships {

    private Ships() { }

    /** All ships of the game this world belongs to, in every dimension. Null when there are none to ask for. */
    public static QueryableShipData<? extends Ship> of(World world) {
        if (world.isRemote) return ShipClient.ships().getAllShips();
        ShipServer server = CoreManager.ships();
        return server == null ? null : server.getShips().getAllShips();
    }

    /** Null when there is none. */
    public static ShipWorld world(World world) {
        if (world.isRemote) return ShipClient.shipsIn(world);
        ShipServer server = CoreManager.ships();
        return server == null ? null : server.getShips();
    }

    public static Iterable<? extends Ship> touching(World world, AxisAlignedBB box) {
        QueryableShipData<? extends Ship> ships = of(world);
        if (ships == null || ships.isEmpty()) return Collections.emptyList();
        return ships.getIntersecting(toJoml(box), ShipServer.dimensionId(world));
    }

    /** The ship whose blocks are kept at this place, or null. */
    public static Ship owning(World world, BlockPos pos) {
        if (!CoreManager.isShipyard(pos.getX() >> 4, pos.getZ() >> 4)) return null;
        QueryableShipData<? extends Ship> ships = of(world);
        return ships == null ? null : ships.getByChunkPos(pos.getX() >> 4, pos.getZ() >> 4, ShipServer.dimensionId(world));
    }

    /** On the client this is the place where the ship is drawn, which is what the player aims at. */
    public static Matrix4dc shipToWorld(Ship ship) {
        return ship instanceof ClientShip ? ((ClientShip) ship).getRenderTransform().getShipToWorld() : ship.getShipToWorld();
    }

    public static Matrix4dc worldToShip(Ship ship) {
        return ship instanceof ClientShip ? ((ClientShip) ship).getRenderTransform().getWorldToShip() : ship.getWorldToShip();
    }

    public static Vec3d transform(Matrix4dc matrix, Vec3d point) {
        Vector3d moved = matrix.transformPosition(new Vector3d(point.x, point.y, point.z));
        return new Vec3d(moved.x, moved.y, moved.z);
    }

    static AABBd toJoml(AxisAlignedBB box) { return new AABBd(box.minX, box.minY, box.minZ, box.maxX, box.maxY, box.maxZ); }
}

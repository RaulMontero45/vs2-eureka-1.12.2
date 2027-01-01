package io.github.raulmontero45.vs2port.ship;

import io.github.raulmontero45.vs2port.CoreManager;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.MathHelper;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.valkyrienskies.core.api.ships.Ship;

/** Lets everything that looks for blocks along a line find ships too: aiming, arrows, buckets and so on. */
public final class ShipRayTracer {

    private ShipRayTracer() { }

    /**
     * Returns the nearer of the hit in the world and the nearest hit on a ship. For a ship, the block position is where the
     * ship keeps that block, but the exact point is where it appears in the world, so that distances stay right.
     */
    /** A ship that is looked through, such as the one someone steers from behind. Only for the thread that sets it. */
    public static final ThreadLocal<Long> IGNORED = new ThreadLocal<>();

    public static RayTraceResult nearest(World world, Vec3d from, Vec3d to, boolean liquids, boolean skipSoft, boolean returnMiss, RayTraceResult hit) {
        if (from == null || to == null || Double.isNaN(from.x + from.y + from.z + to.x + to.y + to.z)) return hit;
        // This is one of the searches below, or something that belongs to a ship already
        if (CoreManager.isShipyard(MathHelper.floor(from.x) >> 4, MathHelper.floor(from.z) >> 4)) return hit;
        double best = hit != null && hit.typeOfHit == RayTraceResult.Type.BLOCK ? hit.hitVec.squareDistanceTo(from) : Double.MAX_VALUE;
        // The shorter constructor with two Vec3d is missing on dedicated servers
        for (Ship ship : Ships.touching(world, new AxisAlignedBB(from.x, from.y, from.z, to.x, to.y, to.z))) {
            if (Long.valueOf(ship.getId()).equals(IGNORED.get())) continue;
            RayTraceResult onShip = world.rayTraceBlocks(Ships.transform(Ships.worldToShip(ship), from),
                Ships.transform(Ships.worldToShip(ship), to), liquids, skipSoft, false);
            if (onShip == null || onShip.typeOfHit != RayTraceResult.Type.BLOCK) continue;
            onShip.hitVec = Ships.transform(Ships.shipToWorld(ship), onShip.hitVec);
            double distance = onShip.hitVec.squareDistanceTo(from);
            if (distance >= best) continue;
            best = distance;
            hit = onShip;
        }
        return hit;
    }
}

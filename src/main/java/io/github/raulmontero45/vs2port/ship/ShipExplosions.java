package io.github.raulmontero45.vs2port.ship;

import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.VS2Config;
import io.github.raulmontero45.vs2port.api.ShipApi;
import java.util.Queue;
import java.util.concurrent.ConcurrentLinkedQueue;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.RayTraceResult;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import org.joml.Vector3d;
import org.valkyrienskies.core.api.ships.PhysShip;
import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.core.api.ships.Ship;

/** Explosions push ships. Translated from VS2's MixinExplosion. */
public final class ShipExplosions {

    private static final Queue<Push> PUSHES = new ConcurrentLinkedQueue<>();

    private record Push(long ship, String dimension, Vector3d force, Vector3d at) { }

    private ShipExplosions() { }

    static { ShipApi.onPhysicsTick(level -> {
        // Each dimension has its own tick
        for (int i = PUSHES.size(); i > 0; i--) {
            Push push = PUSHES.poll();
            if (push == null) return;
            if (!push.dimension.equals(level.getDimension())) {
                PUSHES.add(push);
                continue;
            }
            PhysShip ship = level.getShipById(push.ship);
            if (ship != null) ship.applyWorldForceToModelPos(push.force, push.at);
        }
    }); }

    static void forget() { PUSHES.clear(); }

    /** The place is among the ship's own blocks. */
    public static void push(World world, double x, double y, double z, float size) {
        BlockPos middle = new BlockPos(x, y, z);
        Vec3d center = new Vec3d(middle).add(0.5, 0.5, 0.5);
        int radius = (int) Math.ceil(size);
        for (BlockPos to : BlockPos.getAllInBox(middle.add(-radius, -radius, -radius), middle.add(radius, radius, radius))) {
            RayTraceResult hit = world.rayTraceBlocks(center, new Vec3d(to).add(0.5, 0.5, 0.5), false, true, false);
            if (hit == null || hit.typeOfHit != RayTraceResult.Type.BLOCK) continue;
            Ship ship = Ships.owning(world, hit.getBlockPos());
            if (ship == null) continue;
            Vector3d at = new Vector3d(hit.getBlockPos().getX() + 0.5, hit.getBlockPos().getY() + 0.5, hit.getBlockPos().getZ() + 0.5);
            Vector3d force = new Vector3d(center.x, center.y, center.z);
            double distanceMult = Math.max(0.5, 1 - size / force.distance(at));
            double powerMult = Math.max(0.1, size / 4);
            force.sub(at).normalize().mul(-VS2Config.explosionBlastForce * distanceMult * powerMult);
            // What broke off gets its own push, before this one
            if (ShipSplitter.isOn()) CoreManager.ships().getSplitter().split((WorldServer) world, (ServerShip) ship, part -> {
                Vector3d onPart = part.getWorldToShip().transformPosition(ship.getShipToWorld().transformPosition(new Vector3d(at)));
                if (force.isFinite()) PUSHES.add(new Push(part.getId(), part.getChunkClaimDimension(), force, onPart));
            });
            if (force.isFinite()) PUSHES.add(new Push(ship.getId(), ship.getChunkClaimDimension(), force, at));
        }
    }
}

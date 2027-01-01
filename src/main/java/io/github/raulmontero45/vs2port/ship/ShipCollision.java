package io.github.raulmontero45.vs2port.ship;

import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.client.ShipClient;
import java.util.ArrayList;
import java.util.List;
import kotlin.Pair;
import net.minecraft.entity.Entity;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.MathHelper;
import net.minecraft.world.World;
import org.joml.Vector3d;
import org.joml.Vector3dc;
import org.joml.primitives.AABBd;
import org.joml.primitives.AABBdc;
import org.joml.primitives.AABBic;
import org.valkyrienskies.core.api.ships.QueryableShipData;
import org.valkyrienskies.core.api.ships.Ship;
import org.valkyrienskies.core.internal.collision.VsiConvexPolygonc;
import org.valkyrienskies.core.internal.collision.VsiEntityPolygonCollider;

/** Keeps entities out of the blocks of ships. The core does the maths, because ships can be tilted. Follows VS2. */
public final class ShipCollision {

    /** Larger boxes come from broken positions, and looking up their blocks would freeze the game. */
    private static final double MAX_BOX = 100;

    private ShipCollision() { }

    /** How far an entity really gets, and the ship that stopped it. Null when there is no ship in the way. */
    public static final class Result {
        public final Vector3dc movement;
        public final Long ship;

        Result(Vector3dc movement, Long ship) {
            this.movement = movement;
            this.ship = ship;
        }
    }

    public static Result move(Entity entity, AxisAlignedBB box, double x, double y, double z, double stepHeight) {
        return move(entity.world, box, x, y, z, stepHeight, entity instanceof EntityPlayer ? 0.5 : 0.1);
    }

    /** For something that isn't an entity, such as a particle. */
    public static Result move(World world, AxisAlignedBB box, double x, double y, double z, double stepHeight, double room) {
        AxisAlignedBB reach = box.grow(room, room + stepHeight / 2, room).expand(x, y + stepHeight / 2, z);
        List<VsiConvexPolygonc> blocks = null;
        VsiEntityPolygonCollider collider = CoreManager.core().getEntityPolygonCollider();
        for (Ship ship : Ships.touching(world, reach)) {
            AABBdc inShip = collider.createPolygonFromAABB(Ships.toJoml(reach), ship.getWorldToShip(), null).getEnclosingAABB(new AABBd());
            if (inShip.maxX() - inShip.minX() > MAX_BOX || inShip.maxY() - inShip.minY() > MAX_BOX || inShip.maxZ() - inShip.minZ() > MAX_BOX) continue;
            // Without the entity, or the game would check the world border against the place where ship blocks are kept
            for (AxisAlignedBB block : world.getCollisionBoxes(null, new AxisAlignedBB(
                inShip.minX(), inShip.minY(), inShip.minZ(), inShip.maxX(), inShip.maxY(), inShip.maxZ()))) {
                if (blocks == null) blocks = new ArrayList<>();
                blocks.add(collider.createPolygonFromAABB(Ships.toJoml(block), ship.getShipToWorld(), ship.getId()));
            }
        }
        if (blocks == null) return null;
        Pair<Vector3dc, Long> result = collider.adjustEntityMovementForPolygonCollisions(new Vector3d(x, y, z), Ships.toJoml(box), stepHeight, blocks);
        return new Result(result.getFirst(), result.getSecond());
    }

    /** Whether a ship would catch an entity that falls into this box from {@code depth} above it. */
    public static boolean holds(Entity entity, AxisAlignedBB box, double depth) {
        Result result = move(entity, box.offset(0, depth, 0), 0, -depth, 0, 0);
        return result != null && result.movement.y() > -depth + 1e-6;
    }

    /** How high an entity stands that is put there, if there is a deck. Decks are rarely at a whole height, and who appears inside one falls through. */
    public static double onDeck(Entity entity, double x, double y, double z) {
        Result fall = move(entity, entity.getEntityBoundingBox().offset(x - entity.posX, y + 1.2 - entity.posY, z - entity.posZ), 0, -2.2, 0, 0);
        return fall == null || fall.movement.y() <= -2.2 ? y : y + 1.2 + fall.movement.y();
    }

    /** Whether this box in the world is partly inside the blocks of a ship. */
    public static boolean isInside(World world, AxisAlignedBB box) {
        AxisAlignedBB body = box.shrink(0.01);
        for (Ship ship : Ships.touching(world, body)) {
            for (AxisAlignedBB block : world.getCollisionBoxes(null, ShipBlocksNearby.transform(body, ship.getWorldToShip()))) if (ShipBlocksNearby.overlaps(block, ship, body)) return true;
        }
        return false;
    }

    /** Whether the player stands on a ship or is right next to one, where Minecraft's movement checks are wrong. */
    public static boolean isNear(Entity entity) {
        if (((ShipRider) entity).vs2port$getShip() != null) return true;
        return Ships.touching(entity.world, entity.getEntityBoundingBox().grow(1)).iterator().hasNext();
    }

    /** True while ship blocks around the entity are still on their way. Moving now would let it fall through. */
    public static boolean isWaitingForShip(Entity entity) {
        World world = entity.world;
        if (world.isRemote && entity instanceof EntityPlayer && !ShipClient.ships().isSyncedWithServer()) return true;
        QueryableShipData<? extends Ship> ships = Ships.of(world);
        if (ships == null || ships.isEmpty()) return false;
        String dimension = ShipServer.dimensionId(world);
        for (Ship ship : ships) {
            if (!ship.getChunkClaimDimension().equals(dimension) || NewShips.isInGracePeriod(ship.getId())) continue;
            if (ship.getTransform().getPositionInWorld().distanceSquared(entity.posX, entity.posY, entity.posZ) > 256 * 256) continue;
            AABBd box = Ships.toJoml(entity.getEntityBoundingBox()).transform(ship.getWorldToShip());
            AABBic size = ship.getShipAABB();
            if (size != null && (box.maxY < size.minY() - 16 || box.minY > size.maxY() + 16)) continue;
            for (int x = MathHelper.floor(box.minX - 1) >> 4; x <= MathHelper.floor(box.maxX + 1) >> 4; x++) {
                for (int z = MathHelper.floor(box.minZ - 1) >> 4; z <= MathHelper.floor(box.maxZ + 1) >> 4; z++) {
                    if (ship.getActiveChunksSet().contains(x, z) && world.getChunkProvider().getLoadedChunk(x, z) == null) return true;
                }
            }
        }
        return false;
    }
}

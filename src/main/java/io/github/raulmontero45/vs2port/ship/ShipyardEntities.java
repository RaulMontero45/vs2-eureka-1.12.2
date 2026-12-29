package io.github.raulmontero45.vs2port.ship;

import org.joml.primitives.AABBic;
import net.minecraft.world.WorldServer;
import net.minecraft.world.World;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.entity.item.EntityMinecart;
import net.minecraft.entity.item.EntityEnderCrystal;
import net.minecraft.entity.item.EntityArmorStand;
import java.util.function.Function;
import java.util.List;
import io.github.raulmontero45.vs2port.CoreManager;
import java.util.ArrayList;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.regex.Pattern;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityHanging;
import net.minecraft.entity.EntityList;
import net.minecraft.util.ResourceLocation;
import net.minecraft.util.math.Vec3d;
import org.valkyrienskies.core.api.ships.Ship;

/**
 * Entities that stay among the ship's blocks instead of moving to where the ship appears, such as minecarts and the seats of other
 * mods' chairs. Their riders are in the world. From VS2's VSEntityManager.
 */
public final class ShipyardEntities {

    private static final Pattern SEAT = Pattern.compile("(?<![a-z])(seat|chair)(?![a-z])", Pattern.CASE_INSENSITIVE);
    private static final Map<Class<?>, Boolean> CHOSEN = new ConcurrentHashMap<>(Map.of(ShipSeat.class, false));
    private static final Map<Class<?>, Boolean> GUESSED = new ConcurrentHashMap<>();

    private ShipyardEntities() { }

    public static void choose(Class<? extends Entity> type, boolean stays) { CHOSEN.put(type, stays); }

    public static boolean stays(Entity entity) {
        Boolean chosen = CHOSEN.get(entity.getClass());
        return chosen != null ? chosen : GUESSED.computeIfAbsent(entity.getClass(), type -> guess(entity));
    }

    private static boolean guess(Entity entity) {
        if (entity instanceof EntityHanging || entity instanceof EntityMinecart || entity instanceof EntityArmorStand || entity instanceof EntityEnderCrystal) return true;
        // In this version's mods, the names are usually the other way around
        String type = entity.getClass().getSimpleName().toLowerCase();
        ResourceLocation name = EntityList.getKey(entity);
        return type.contains("seatentity") || type.contains("entityseat") || name != null && SEAT.matcher(name.getPath()).find();
    }

    public static boolean isThere(Entity entity) { return CoreManager.isShipyard((int) Math.floor(entity.posX) >> 4, (int) Math.floor(entity.posZ) >> 4); }

    /** Minecarts that ran off the ship, or whose ship is gone. Returns whether it did. From VS2's MixinEntity. */
    public static boolean leaveShip(Entity entity, double walked) {
        if (!isThere(entity)) return false;
        Ship ship = Ships.owning(entity.world, entity.getPosition());
        if (ship == null) return false;
        AABBic blocks = ship.getShipAABB();
        if (blocks != null && blocks.isValid()) {
            // Things on a flat ship are above its blocks, so there is some room at the top
            AxisAlignedBB room = new AxisAlignedBB(blocks.minX(), blocks.minY(), blocks.minZ(), blocks.maxX(), blocks.maxY(), blocks.maxZ()).grow(-0.25, 1.5, -0.25);
            if (room.intersects(entity.getEntityBoundingBox()) || walked <= 0.05) return false;
        }
        ShipEntities.moveToWorld(entity, ship);
        return true;
    }

    /** When a ship became blocks again. What still lives on it stays in the world. */
    static void leaveAll(WorldServer world, Ship ship) {
        for (Entity entity : new ArrayList<>(world.loadedEntityList)) {
            Ship owner = entity.isDead || !isThere(entity) ? null : Ships.owning(world, entity.getPosition());
            if (owner == null || owner.getId() != ship.getId()) continue;
            if (entity instanceof EntityHanging hanging) {
                hanging.setDead();
                hanging.onBroken(null);
            } else {
                ShipEntities.moveToWorld(entity, ship);
            }
        }
    }

    /** What lives on ships that this box in the world touches. From VS2's MixinEntitySectionStorage. */
    public static <T extends Entity> void findOnShips(World world, AxisAlignedBB box, List<T> found, Function<AxisAlignedBB, List<T>> search) {
        for (Ship ship : Ships.touching(world, box)) {
            for (T entity : search.apply(ShipBlocksNearby.transform(box, ship.getWorldToShip()))) if (isThere(entity)) found.add(entity);
        }
    }

    /** After such an entity has put its rider among the ship's blocks. */
    public static void bringRider(Entity vehicle, Entity rider) {
        if (!isThere(vehicle) || !isThere(rider)) return;
        if (Ships.owning(vehicle.world, vehicle.getPosition()) == null) {
            rider.dismountRidingEntity();
            return;
        }
        Vec3d at = ShipEntities.toWorld(rider.world, rider.posX, rider.posY, rider.posZ);
        rider.setPosition(at.x, at.y, at.z);
    }

    /** Called right after the ships moved, on both sides. */
    static void follow(Entity vehicle) {
        Ship ship = Ships.owning(vehicle.world, vehicle.getPosition());
        for (Entity rider : new ArrayList<>(vehicle.getPassengers())) {
            vehicle.updatePassenger(rider);
            bringRider(vehicle, rider);
            if (vehicle.world.isRemote && ship != null) ShipDragger.turn(rider, ship);
        }
    }
}

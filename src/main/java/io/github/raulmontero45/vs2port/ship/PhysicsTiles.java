package io.github.raulmontero45.vs2port.ship;

import io.github.raulmontero45.vs2port.Guard;
import io.github.raulmontero45.vs2port.api.PhysicsEntity;
import io.github.raulmontero45.vs2port.api.PhysicsTile;
import io.github.raulmontero45.vs2port.api.ShipApi;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.world.World;
import org.valkyrienskies.core.api.ships.Ship;

/** Brings the physics tick to block entities and entities. */
public final class PhysicsTiles {

    private record Place(String dimension, Long ship) { }

    private static final Place UNKNOWN = new Place("", null);
    private static final Map<PhysicsTile, Place> TILES = new ConcurrentHashMap<>();
    private static final Map<PhysicsEntity, String> ENTITIES = new ConcurrentHashMap<>();

    static { ShipApi.onPhysicsTick(level -> {
        TILES.forEach((tile, place) -> {
            if (place.dimension.equals(level.getDimension())) Guard.run(tile, () -> tile.physTick(place.ship == null ? null : level.getShipById(place.ship), level));
        });
        ENTITIES.forEach((entity, dimension) -> {
            if (dimension.equals(level.getDimension())) Guard.run(entity, () -> entity.physTick(level));
        });
    }); }

    private PhysicsTiles() { }

    public static void add(PhysicsTile tile) { if (tile.getWorld() == null || !tile.getWorld().isRemote) TILES.put(tile, UNKNOWN); }

    public static void remove(PhysicsTile tile) { TILES.remove(tile); }

    public static void add(PhysicsEntity entity, World world) { if (!world.isRemote) ENTITIES.put(entity, ShipServer.dimensionId(world)); }

    public static void remove(PhysicsEntity entity) { ENTITIES.remove(entity); }

    /** Every tick. Finds out where the new ones are, which they don't know themselves while they are being added. */
    static void update() {
        TILES.replaceAll((tile, place) -> {
            if (place != UNKNOWN || tile.getWorld() == null) return place;
            Ship ship = Ships.owning(tile.getWorld(), tile.getPos());
            return new Place(ShipServer.dimensionId(tile.getWorld()), ship == null ? null : ship.getId());
        });
        TILES.keySet().removeIf(tile -> tile.isInvalid() || tile.getWorld() != null && tile.getWorld().isRemote);
    }

    static void forget() {
        TILES.clear();
        ENTITIES.clear();
    }
}

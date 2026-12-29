package io.github.raulmontero45.vs2port.ship;

import io.github.raulmontero45.vs2port.VS2Config;
import io.github.raulmontero45.vs2port.api.ShipApi;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import org.joml.Vector3ic;
import org.valkyrienskies.core.api.ships.PhysShip;
import org.valkyrienskies.core.api.ships.ServerShip;
import org.valkyrienskies.core.api.world.connectivity.ConnectionStatus;
import org.valkyrienskies.core.internal.world.VsiServerShipWorld;

/** Closed rooms make a ship float, if the settings say so. Translated from VS2's BuoyancyHandlerAttachment and BlockStateInfo. */
final class AirPockets {

    /** How many blocks of closed air each ship has. */
    private static final Map<Long, Double> VOLUMES = new ConcurrentHashMap<>();

    static { ShipApi.onPhysicsTick(level -> {
        if (!VS2Config.enablePocketBuoyancy) return;
        VOLUMES.forEach((id, volume) -> {
            PhysShip ship = level.getShipById(id);
            if (ship != null) ship.setBuoyantFactor(1 + volume * VS2Config.buoyancyFactorPerPocketVolume);
        });
    }); }

    private AirPockets() { }

    /** After a block of the ship has changed. */
    static void update(VsiServerShipWorld ships, ServerShip ship) {
        String dimension = ship.getChunkClaimDimension();
        double total = 0;
        for (Vector3ic at : ships.getAllAirComponentsFromClaim(dimension, ship.getChunkClaim())) {
            if (ships.isIsolatedAir(at.x(), at.y(), at.z(), dimension) == ConnectionStatus.DISCONNECTED) total += ships.getAirComponentSize(at.x(), at.y(), at.z(), dimension);
        }
        // A room that was opened no longer lifts the ship
        if (total > 0) VOLUMES.put(ship.getId(), total);
        else if (VOLUMES.containsKey(ship.getId())) VOLUMES.put(ship.getId(), 0.0);
    }

    static void forget() { VOLUMES.clear(); }
}

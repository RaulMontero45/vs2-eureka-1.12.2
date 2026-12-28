package io.github.raulmontero45.vs2port;

import io.github.raulmontero45.vs2port.core.CoreHooks;
import io.github.raulmontero45.vs2port.ship.ShipPlayer;
import io.github.raulmontero45.vs2port.ship.ShipServer;
import io.netty.buffer.ByteBuf;
import java.nio.file.Path;
import org.valkyrienskies.core.api.world.ShipWorld;
import org.valkyrienskies.core.internal.hooks.VsiPlayState;
import org.valkyrienskies.core.internal.world.VsiPlayer;

/** Connects vs-core to the running game. */
class GameHooks extends CoreHooks {

    /** What only a game with a screen can answer. */
    interface Client {
        VsiPlayState playState();
        ShipWorld ships();
    }

    private final Client client;

    /** {@code client} is null on a dedicated server. */
    GameHooks(Client client, Path configDir) {
        super(client != null, configDir, () -> {
            ShipServer ships = CoreManager.ships();
            return ships == null ? null : ships.getShips();
        });
        this.client = client;
    }

    @Override public VsiPlayState getPlayState() { return client == null ? VsiPlayState.SERVERSIDE : client.playState(); }
    @Override public void sendToServer(ByteBuf data) { Network.sendToServer(data); }
    @Override public void sendToClient(ByteBuf data, VsiPlayer player) { Network.sendToClient(data, ((ShipPlayer) player).player); }

    @Override
    public ShipWorld getCurrentShipClientWorld() {
        if (client == null) throw new UnsupportedOperationException("A dedicated server has no client ships");
        return client.ships();
    }
}

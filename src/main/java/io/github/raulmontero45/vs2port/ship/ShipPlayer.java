package io.github.raulmontero45.vs2port.ship;

import java.util.HashSet;
import java.util.Set;
import java.util.UUID;
import net.minecraft.entity.player.EntityPlayerMP;
import org.joml.Vector3d;
import org.valkyrienskies.core.internal.world.VsiPlayer;
import org.valkyrienskies.core.internal.world.VsiPlayerState;

/** A player, as vs-core sees one. Two are equal when they stand for the same person. */
public final class ShipPlayer implements VsiPlayer {

    public final EntityPlayerMP player;
    private final Set<Long> forceWatching = new HashSet<>();

    ShipPlayer(EntityPlayerMP player) {
        this.player = player;
    }

    @Override public Vector3d getPosition(Vector3d dest) { return dest.set(player.posX, player.posY, player.posZ); }
    @Override public String getDimension() { return ShipServer.dimensionId(player.world); }
    @Override public UUID getUuid() { return player.getUniqueID(); }
    @Override public boolean isAdmin() { return player.canUseCommand(4, ""); }
    @Override public Set<Long> getForceWatchingShips() { return forceWatching; }

    @Override
    public VsiPlayerState getPlayerState() {
        Vector3d moved = new Vector3d(player.posX - player.prevPosX, player.posY - player.prevPosY, player.posZ - player.prevPosZ);
        return new VsiPlayerState(getPosition(new Vector3d()), moved, getDimension(), null, null);
    }

    @Override public int hashCode() { return getUuid().hashCode(); }
    @Override public boolean equals(Object o) { return o instanceof ShipPlayer && ((ShipPlayer) o).getUuid().equals(getUuid()); }
}

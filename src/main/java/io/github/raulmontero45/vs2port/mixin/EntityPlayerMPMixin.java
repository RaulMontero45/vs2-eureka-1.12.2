package io.github.raulmontero45.vs2port.mixin;

import io.github.raulmontero45.vs2port.VS2Config;
import io.github.raulmontero45.vs2port.ship.ShipRider;
import io.github.raulmontero45.vs2port.ship.Ships;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.valkyrienskies.core.api.ships.QueryableShipData;
import org.valkyrienskies.core.api.ships.Ship;

/** Who leaves the game on a ship comes back on that ship, wherever it is then. From VS2's teleport_reconnected_player_to_ship. */
@Mixin(EntityPlayerMP.class)
public abstract class EntityPlayerMPMixin {

    @Inject(method = "writeEntityToNBT", at = @At("RETURN"))
    private void vs2port$rememberLastShip(NBTTagCompound tag, CallbackInfo ci) {
        EntityPlayerMP self = (EntityPlayerMP) (Object) this;
        Long id = ShipRider.shipOf(self);
        QueryableShipData<? extends Ship> ships = Ships.of(self.world);
        Ship ship = id == null || ships == null ? null : ships.getById(id);
        if (ship == null) return;
        Vec3d at = Ships.transform(ship.getWorldToShip(), self.getPositionVector());
        tag.setLong("LastShipId", id);
        tag.setDouble("RelativeShipX", at.x);
        tag.setDouble("RelativeShipY", at.y);
        tag.setDouble("RelativeShipZ", at.z);
    }

    @Inject(method = "readEntityFromNBT", at = @At("RETURN"))
    private void vs2port$teleportToShip(NBTTagCompound tag, CallbackInfo ci) {
        EntityPlayerMP self = (EntityPlayerMP) (Object) this;
        QueryableShipData<? extends Ship> ships = Ships.of(self.world);
        Ship ship = ships == null || !tag.hasKey("LastShipId") ? null : ships.getById(tag.getLong("LastShipId"));
        // The ship may not exist anymore
        if (ship == null || !VS2Config.teleportReconnectedPlayers) return;
        Vec3d at = Ships.transform(ship.getShipToWorld(), new Vec3d(tag.getDouble("RelativeShipX"), tag.getDouble("RelativeShipY"), tag.getDouble("RelativeShipZ")));
        self.setPosition(at.x, at.y, at.z);
    }
}

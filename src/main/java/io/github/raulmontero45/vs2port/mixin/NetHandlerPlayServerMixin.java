package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.sugar.Local;
import net.minecraft.network.play.client.CPacketVehicleMove;
import net.minecraft.entity.MoverType;
import net.minecraft.entity.Entity;
import io.github.raulmontero45.vs2port.VS2Config;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.ship.ShipCollision;
import io.github.raulmontero45.vs2port.ship.Ships;
import java.util.Collections;
import java.util.Set;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.network.NetHandlerPlayServer;
import net.minecraft.network.play.client.CPacketPlayerDigging;
import net.minecraft.network.play.server.SPacketPlayerPosLook;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import net.minecraft.world.WorldServer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.ModifyVariable;
import org.valkyrienskies.core.api.ships.Ship;

/** The server's checks against cheating don't know ships. */
@Mixin(NetHandlerPlayServer.class)
public abstract class NetHandlerPlayServerMixin {

    /** A ship is a moment further on the server than on the player's screen, so their positions never fit exactly. */
    @WrapOperation(method = "processPlayer", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/entity/player/EntityPlayerMP;isInvulnerableDimensionChange()Z"))
    private boolean vs2port$trustNearShips(EntityPlayerMP player, Operation<Boolean> original) {
        return original.call(player) || !VS2Config.enableMovementChecks && ShipCollision.isNear(player);
    }

    /** Who is sent to a block of a ship, for example by /tp, arrives where it appears. */
    @WrapMethod(method = "setPlayerLocation(DDDFFLjava/util/Set;)V")
    private void vs2port$goToShip(double x, double y, double z, float yaw, float pitch, Set<SPacketPlayerPosLook.EnumFlags> relative, Operation<Void> original) {
        World world = ((NetHandlerPlayServer) (Object) this).player.world;
        Ship ship = VS2Config.transformTeleports ? Ships.owning(world, new BlockPos(x, y, z)) : null;
        if (ship == null) {
            original.call(x, y, z, yaw, pitch, relative);
            return;
        }
        Vec3d at = Ships.transform(ship.getShipToWorld(), new Vec3d(x, y, z));
        original.call(at.x, at.y, at.z, yaw, pitch, Collections.<SPacketPlayerPosLook.EnumFlags>emptySet());
    }

    /** Or players on ships would be kicked for flying. */
    @WrapOperation(method = "processPlayer", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/WorldServer;checkBlockCollision(Lnet/minecraft/util/math/AxisAlignedBB;)Z"))
    private boolean vs2port$standOnShips(WorldServer world, AxisAlignedBB box, Operation<Boolean> original) {
        return original.call(world, box) || Ships.touching(world, box).iterator().hasNext();
    }

    @WrapOperation(method = "processTryUseItemOnBlock", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayerMP;getDistanceSq(DDD)D"))
    private double vs2port$reachAnyBlock(EntityPlayerMP player, double x, double y, double z, Operation<Double> original) {
        return VS2Config.enableInteractDistanceChecks ? original.call(player, x, y, z) : 0;
    }

    @WrapOperation(method = "processUseEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/player/EntityPlayerMP;getDistanceSq(Lnet/minecraft/entity/Entity;)D"))
    private double vs2port$reachAnyEntity(EntityPlayerMP player, Entity entity, Operation<Double> original) {
        return VS2Config.enableInteractDistanceChecks ? original.call(player, entity) : 0;
    }

    /** The distance to the block a player digs. The game measures from 1.5 above the feet. */
    @ModifyVariable(method = "processPlayerDigging", at = @At("STORE"), index = 10)
    private double vs2port$digOnShips(double distance, CPacketPlayerDigging packet) {
        EntityPlayerMP player = ((NetHandlerPlayServer) (Object) this).player;
        if (!VS2Config.enableInteractDistanceChecks) return 0;
        BlockPos pos = packet.getPosition();
        Ship ship = Ships.owning(player.world, pos);
        if (ship == null) return distance;
        return Ships.transform(ship.getShipToWorld(), new Vec3d(pos).add(0.5, 0.5, 0.5)).squareDistanceTo(player.posX, player.posY + 1.5, player.posZ);
    }

    // The same for who rides a horse or a boat there. From VS2's MixinServerGamePacketListenerImpl

    @WrapOperation(method = "processVehicleMove", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/WorldServer;checkBlockCollision(Lnet/minecraft/util/math/AxisAlignedBB;)Z"))
    private boolean vs2port$rideOnShips(WorldServer world, AxisAlignedBB box, Operation<Boolean> original) {
        return original.call(world, box) || Ships.touching(world, box).iterator().hasNext();
    }

    @WrapOperation(method = "processVehicleMove", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;move(Lnet/minecraft/entity/MoverType;DDD)V"))
    private void vs2port$trustRidersNearShips(Entity vehicle, MoverType type, double x, double y, double z, Operation<Void> original, @Local(argsOnly = true) CPacketVehicleMove packet) {
        original.call(vehicle, type, x, y, z);
        Vec3d at = new Vec3d(packet.getX(), packet.getY(), packet.getZ());
        // Only for the difference that a moving ship makes
        if (!VS2Config.enableMovementChecks && at.squareDistanceTo(vehicle.posX, vehicle.posY, vehicle.posZ) < 100 && ShipCollision.isNear(vehicle)) vehicle.setPosition(at.x, at.y, at.z);
    }
}

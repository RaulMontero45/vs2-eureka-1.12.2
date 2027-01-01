package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.VS2Config;
import io.github.raulmontero45.vs2port.ship.ShipEntities;
import io.github.raulmontero45.vs2port.ship.ShipyardEntities;
import net.minecraft.command.server.CommandTeleport;
import net.minecraft.entity.Entity;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Mobs that are sent to a block of a ship arrive where it appears, like players. */
@Mixin(CommandTeleport.class)
public abstract class CommandTeleportMixin {

    @WrapOperation(method = "doTeleport", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;setLocationAndAngles(DDDFF)V"))
    private static void vs2port$toShip(Entity entity, double x, double y, double z, float yaw, float pitch, Operation<Void> original) {
        Vec3d at = !VS2Config.transformTeleports || ShipyardEntities.stays(entity) ? new Vec3d(x, y, z) : ShipEntities.toWorld(entity.world, x, y, z);
        original.call(entity, at.x, at.y, at.z, yaw, pitch);
    }
}

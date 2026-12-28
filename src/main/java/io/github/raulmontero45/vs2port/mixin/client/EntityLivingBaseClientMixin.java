package io.github.raulmontero45.vs2port.mixin.client;

import io.github.raulmontero45.vs2port.ship.ShipRider;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

/** Apart from EntityLivingBaseMixin, because a dedicated server doesn't have this method and would not start. */
@Mixin(EntityLivingBase.class)
public abstract class EntityLivingBaseClientMixin {

    /** Who stands on a ship moves with it, see ShipDragger. */
    @Inject(method = "setPositionAndRotationDirect", at = @At("HEAD"), cancellable = true)
    private void vs2port$stayOnShip(double x, double y, double z, float yaw, float pitch, int steps, boolean teleport, CallbackInfo ci) {
        if (((ShipRider) this).vs2port$getSpot() == null) return;
        ((Entity) (Object) this).rotationPitch = pitch;
        ci.cancel();
    }
}

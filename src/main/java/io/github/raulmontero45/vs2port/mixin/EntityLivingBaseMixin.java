package io.github.raulmontero45.vs2port.mixin;

import io.github.raulmontero45.vs2port.ship.ShipSeat;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(EntityLivingBase.class)
public abstract class EntityLivingBaseMixin {

    /** Who leaves the seat stays there. The game would look for solid ground nearby, and doesn't know the ship. */
    @Inject(method = "dismountEntity", at = @At("HEAD"), cancellable = true)
    private void vs2port$leaveSeat(Entity vehicle, CallbackInfo ci) {
        if (!(vehicle instanceof ShipSeat)) return;
        ((Entity) (Object) this).setPositionAndUpdate(vehicle.posX, vehicle.posY + 0.05, vehicle.posZ);
        ci.cancel();
    }
}

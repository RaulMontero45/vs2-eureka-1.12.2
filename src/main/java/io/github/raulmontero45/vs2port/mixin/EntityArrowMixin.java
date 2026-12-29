package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.raulmontero45.vs2port.ship.ShipBlocksNearby;
import io.github.raulmontero45.vs2port.ship.ShipEntities;
import io.github.raulmontero45.vs2port.ship.Ships;
import io.github.raulmontero45.vs2port.ship.ShipyardEntities;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.EntityArrow;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.RayTraceResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.valkyrienskies.core.api.ships.Ship;

/** Arrows stick in ships. From VS2's MixinProjectile. */
@Mixin(EntityArrow.class)
public abstract class EntityArrowMixin {

    @Inject(method = "onHit", at = @At("HEAD"))
    private void vs2port$stickInShip(RayTraceResult hit, CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (hit.typeOfHit != RayTraceResult.Type.BLOCK || ShipyardEntities.isThere(self)) return;
        Ship ship = Ships.owning(self.world, hit.getBlockPos());
        if (ship == null) return;
        hit.hitVec = Ships.transform(ship.getWorldToShip(), hit.hitVec);
        ShipEntities.moveToShip(self, ship);
    }

    /** When its block is gone. */
    @Inject(method = "onUpdate", at = @At("HEAD"))
    private void vs2port$leaveShip(CallbackInfo ci) {
        Entity self = (Entity) (Object) this;
        if (!ShipyardEntities.isThere(self) || self.world.collidesWithAnyBlock(self.getEntityBoundingBox().grow(0.1))) return;
        Ship ship = Ships.owning(self.world, self.getPosition());
        if (ship != null) ShipEntities.moveToWorld(self, ship);
    }

    /** Hits what lives on ships where it appears. From VS2's ProjectileUtilMixin. */
    @ModifyExpressionValue(method = "findEntityOnPath", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;getEntityBoundingBox()Lnet/minecraft/util/math/AxisAlignedBB;"))
    private AxisAlignedBB vs2port$hitOnShips(AxisAlignedBB box) { return ShipBlocksNearby.toWorld(((Entity) (Object) this).world, box); }
}

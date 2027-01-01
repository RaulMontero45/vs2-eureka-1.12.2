package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.ship.ShipBlocksNearby;
import io.github.raulmontero45.vs2port.ship.ShipEntities;
import io.github.raulmontero45.vs2port.ship.Ships;
import io.github.raulmontero45.vs2port.ship.ShipyardEntities;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.EntityFishHook;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import org.joml.Vector3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.valkyrienskies.core.api.ships.Ship;

/**
 * Fishing hooks catch what lives on ships. VS2 puts hooks that hit a ship among its blocks, like arrows. Here they stay in the world
 * and the ship carries them, because this version of the game draws the line from the hook to the player, and the player is there.
 */
@Mixin(EntityFishHook.class)
public abstract class EntityFishHookMixin {

    /** From VS2's ProjectileUtilMixin. */
    @ModifyExpressionValue(method = "checkCollision", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;getEntityBoundingBox()Lnet/minecraft/util/math/AxisAlignedBB;"))
    private AxisAlignedBB vs2port$hitOnShips(AxisAlignedBB box) { return ShipBlocksNearby.toWorld(((Entity) (Object) this).world, box); }

    /** Where what it caught appears. */
    @WrapOperation(method = "onUpdate", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/projectile/EntityFishHook;setPosition(DDD)V", ordinal = 0))
    private void vs2port$hangOnShip(EntityFishHook self, double x, double y, double z, Operation<Void> original) {
        Vec3d at = ShipEntities.toWorld(self.world, x, y, z);
        original.call(self, at.x, at.y, at.z);
    }

    @WrapMethod(method = "bringInHookedEntity")
    private void vs2port$pullOnShip(Operation<Void> original) {
        Entity caught = ((EntityFishHook) (Object) this).caughtEntity;
        Ship ship = caught == null || !ShipyardEntities.isThere(caught) ? null : Ships.owning(caught.world, caught.getPosition());
        if (ship == null) {
            original.call();
            return;
        }
        Vec3d before = new Vec3d(caught.motionX, caught.motionY, caught.motionZ);
        original.call();
        Vector3d pull = ship.getWorldToShip().transformDirection(new Vector3d(caught.motionX - before.x, caught.motionY - before.y, caught.motionZ - before.z));
        caught.motionX = before.x + pull.x;
        caught.motionY = before.y + pull.y;
        caught.motionZ = before.z + pull.z;
    }
}

package io.github.raulmontero45.vs2port.mixin;

import io.github.raulmontero45.vs2port.ship.ShipEntities;
import io.github.raulmontero45.vs2port.ship.ShipyardEntities;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.ship.ShipBlocksNearby;
import io.github.raulmontero45.vs2port.ship.ShipExplosions;
import java.util.List;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityHanging;
import net.minecraft.util.math.AxisAlignedBB;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.Explosion;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Explosions break and push ships. Translated from VS2's class with the same name. */
@Mixin(Explosion.class)
public abstract class ExplosionMixin {

    @Unique private boolean vs2port$onShip;

    @WrapMethod(method = "doExplosionA")
    private void vs2port$explodeShips(Operation<Void> original) {
        ExplosionAccessor self = (ExplosionAccessor) this;
        World world = self.vs2port$getWorld();
        double x = self.vs2port$getX();
        double y = self.vs2port$getY();
        double z = self.vs2port$getZ();
        // A bed or an end crystal on a ship. What is around it is in the world, and the ship itself comes below, like any other
        Vec3d inWorld = ShipEntities.toWorld(world, x, y, z);
        self.vs2port$setX(inWorld.x);
        self.vs2port$setY(inWorld.y);
        self.vs2port$setZ(inWorld.z);
        original.call();
        vs2port$onShip = true;
        try {
            for (Vec3d at : ShipBlocksNearby.toNearbyShips(world, inWorld.x, inWorld.y, inWorld.z, self.vs2port$getSize())) {
                self.vs2port$setX(at.x);
                self.vs2port$setY(at.y);
                self.vs2port$setZ(at.z);
                original.call();
                if (!world.isRemote) ShipExplosions.push(world, at.x, at.y, at.z, self.vs2port$getSize());
            }
        } finally {
            self.vs2port$setX(x);
            self.vs2port$setY(y);
            self.vs2port$setZ(z);
            vs2port$onShip = false;
        }
    }

    /** All but what lives on the ship was already hit from the world. */
    @WrapOperation(method = "doExplosionA", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/world/World;getEntitiesWithinAABBExcludingEntity(Lnet/minecraft/entity/Entity;Lnet/minecraft/util/math/AxisAlignedBB;)Ljava/util/List;"))
    private List<Entity> vs2port$hitOnce(World world, Entity except, AxisAlignedBB box, Operation<List<Entity>> original) {
        List<Entity> found = original.call(world, except, box);
        if (vs2port$onShip) found.removeIf(entity -> !ShipyardEntities.isThere(entity));
        return found;
    }
}

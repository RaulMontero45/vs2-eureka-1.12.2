package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.raulmontero45.vs2port.ship.ShipBlocksNearby;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.ProjectileHelper;
import net.minecraft.util.math.AxisAlignedBB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Fireballs hit what lives on ships where it appears. From VS2's ProjectileUtilMixin. */
@Mixin(ProjectileHelper.class)
public abstract class ProjectileHelperMixin {

    @ModifyExpressionValue(method = "forwardsRaycast", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;getEntityBoundingBox()Lnet/minecraft/util/math/AxisAlignedBB;"))
    private static AxisAlignedBB vs2port$hitOnShips(AxisAlignedBB box, Entity projectile, boolean entities, boolean ignore, Entity except) {
        return ShipBlocksNearby.toWorld(projectile.world, box);
    }
}

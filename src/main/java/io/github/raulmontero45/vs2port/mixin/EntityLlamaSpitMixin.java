package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.raulmontero45.vs2port.ship.ShipBlocksNearby;
import net.minecraft.entity.Entity;
import net.minecraft.entity.projectile.EntityLlamaSpit;
import net.minecraft.util.math.AxisAlignedBB;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Hits what lives on ships where it appears. From VS2's ProjectileUtilMixin. */
@Mixin(EntityLlamaSpit.class)
public abstract class EntityLlamaSpitMixin {

    @ModifyExpressionValue(method = "getHitEntity", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/Entity;getEntityBoundingBox()Lnet/minecraft/util/math/AxisAlignedBB;"))
    private AxisAlignedBB vs2port$hitOnShips(AxisAlignedBB box) { return ShipBlocksNearby.toWorld(((Entity) (Object) this).world, box); }
}

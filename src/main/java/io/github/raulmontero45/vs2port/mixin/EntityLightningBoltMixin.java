package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.ship.ShipWeather;
import net.minecraft.entity.Entity;
import net.minecraft.entity.effect.EntityLightningBolt;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Lightning sets fire to the ship it strikes. From VS2's class of the same name. */
@Mixin(EntityLightningBolt.class)
public abstract class EntityLightningBoltMixin {

    @WrapOperation(method = "onUpdate", at = @At(value = "NEW", target = "(Lnet/minecraft/entity/Entity;)Lnet/minecraft/util/math/BlockPos;"))
    private BlockPos vs2port$onShip(Entity bolt, Operation<BlockPos> original) { return ShipWeather.strikes((EntityLightningBolt) (Object) this, original.call(bolt)); }
}

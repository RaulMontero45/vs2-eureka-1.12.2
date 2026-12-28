package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.ship.ShipEntities;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Animals can be tied to fences on ships. From VS2's shipyard_leashing. */
@Mixin(EntityCreature.class)
public abstract class EntityCreatureMixin {

    @WrapOperation(method = "updateLeashedState", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;posX:D"))
    private double vs2port$leashX(Entity holder, Operation<Double> original) { return ShipEntities.toWorld(holder.world, holder.posX, holder.posY, holder.posZ).x; }

    @WrapOperation(method = "updateLeashedState", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;posY:D"))
    private double vs2port$leashY(Entity holder, Operation<Double> original) { return ShipEntities.toWorld(holder.world, holder.posX, holder.posY, holder.posZ).y; }

    @WrapOperation(method = "updateLeashedState", at = @At(value = "FIELD", target = "Lnet/minecraft/entity/Entity;posZ:D"))
    private double vs2port$leashZ(Entity holder, Operation<Double> original) { return ShipEntities.toWorld(holder.world, holder.posX, holder.posY, holder.posZ).z; }

    @WrapOperation(method = "updateLeashedState", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/EntityCreature;getDistance(Lnet/minecraft/entity/Entity;)F"))
    private float vs2port$leashLength(EntityCreature self, Entity holder, Operation<Float> original) {
        return (float) self.getPositionVector().distanceTo(ShipEntities.toWorld(holder.world, holder.posX, holder.posY, holder.posZ));
    }
}

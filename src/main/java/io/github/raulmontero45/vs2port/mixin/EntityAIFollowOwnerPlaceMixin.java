package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.ship.ShipCollision;
import net.minecraft.entity.ai.EntityAIFollowOwner;
import net.minecraft.entity.passive.EntityTameable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityAIFollowOwner.class)
public abstract class EntityAIFollowOwnerPlaceMixin {

    /** The deck is rarely at a whole height, and a pet that appears inside it falls through. */
    @WrapOperation(method = "updateTask", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/passive/EntityTameable;setLocationAndAngles(DDDFF)V"))
    private void vs2port$landOnDeck(EntityTameable pet, double x, double y, double z, float yaw, float pitch, Operation<Void> original) {
        original.call(pet, x, ShipCollision.onDeck(pet, x, y, z), z, yaw, pitch);
    }
}

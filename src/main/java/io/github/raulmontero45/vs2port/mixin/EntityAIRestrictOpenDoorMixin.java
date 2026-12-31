package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.ship.ShipVillages;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.ai.EntityAIRestrictOpenDoor;
import net.minecraft.util.math.BlockPos;
import net.minecraft.village.VillageDoorInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

/** Villagers stay inside at night, in houses on ships as well. */
@Mixin(EntityAIRestrictOpenDoor.class)
public abstract class EntityAIRestrictOpenDoorMixin {

    @Accessor("entity") abstract EntityCreature vs2port$getEntity();

    @WrapOperation(method = "shouldExecute", at = @At(value = "INVOKE", target = "Lnet/minecraft/village/VillageDoorInfo;getDistanceToInsideBlockSq(Lnet/minecraft/util/math/BlockPos;)I"))
    private int vs2port$distanceOnShip(VillageDoorInfo door, BlockPos pos, Operation<Integer> original) {
        return original.call(door, ShipVillages.toShipOf(vs2port$getEntity().world, door.getDoorBlockPos(), pos));
    }

    @WrapOperation(method = "shouldContinueExecuting", at = @At(value = "INVOKE", target = "Lnet/minecraft/village/VillageDoorInfo;isInsideSide(Lnet/minecraft/util/math/BlockPos;)Z"))
    private boolean vs2port$insideOnShip(VillageDoorInfo door, BlockPos pos, Operation<Boolean> original) {
        return original.call(door, ShipVillages.toShipOf(vs2port$getEntity().world, door.getDoorBlockPos(), pos));
    }
}

package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.ship.ShipVillages;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.ai.EntityAIMoveThroughVillage;
import net.minecraft.util.math.BlockPos;
import net.minecraft.village.VillageDoorInfo;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

/** Zombies and iron golems walk from door to door on ships as well. */
@Mixin(EntityAIMoveThroughVillage.class)
public abstract class EntityAIMoveThroughVillageMixin {

    @Accessor("entity") abstract EntityCreature vs2port$getEntity();

    @ModifyExpressionValue(method = "shouldExecute", at = @At(value = "INVOKE",
        target = "Lnet/minecraft/village/VillageDoorInfo;getDoorBlockPos()Lnet/minecraft/util/math/BlockPos;"))
    private BlockPos vs2port$doorOnShip(BlockPos door) { return ShipVillages.toWorld(vs2port$getEntity().world, door); }

    @WrapOperation(method = "findNearestDoor", at = @At(value = "INVOKE", target = "Lnet/minecraft/village/VillageDoorInfo;getDistanceSquared(III)I"))
    private int vs2port$distanceOnShip(VillageDoorInfo door, int x, int y, int z, Operation<Integer> original) {
        BlockPos seen = ShipVillages.toShipOf(vs2port$getEntity().world, door.getDoorBlockPos(), new BlockPos(x, y, z));
        return original.call(door, seen.getX(), seen.getY(), seen.getZ());
    }
}

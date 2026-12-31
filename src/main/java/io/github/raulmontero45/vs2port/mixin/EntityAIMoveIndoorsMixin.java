package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.ModifyExpressionValue;
import io.github.raulmontero45.vs2port.ship.ShipVillages;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.ai.EntityAIMoveIndoors;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

/** Villagers go into houses on ships at night. From VS2's MixinSetClosestHomeAsWalkTarget. */
@Mixin(EntityAIMoveIndoors.class)
public abstract class EntityAIMoveIndoorsMixin {

    @Accessor("entity") abstract EntityCreature vs2port$getEntity();

    @ModifyExpressionValue(method = {"startExecuting", "resetTask"}, at = @At(value = "INVOKE",
        target = "Lnet/minecraft/village/VillageDoorInfo;getInsideBlockPos()Lnet/minecraft/util/math/BlockPos;"))
    private BlockPos vs2port$houseOnShip(BlockPos inside) { return ShipVillages.toWorld(vs2port$getEntity().world, inside); }
}

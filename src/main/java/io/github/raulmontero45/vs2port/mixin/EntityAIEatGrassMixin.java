package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.ship.ShipBlocksNearby;
import net.minecraft.entity.EntityLiving;
import net.minecraft.entity.ai.EntityAIEatGrass;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

/** Sheep eat the grass of ships. */
@Mixin(EntityAIEatGrass.class)
public abstract class EntityAIEatGrassMixin {

    @Accessor("grassEaterEntity") abstract EntityLiving vs2port$getSheep();

    @WrapOperation(method = {"shouldExecute", "updateTask"}, at = @At(value = "NEW", target = "(DDD)Lnet/minecraft/util/math/BlockPos;"))
    private BlockPos vs2port$grassOnShip(double x, double y, double z, Operation<BlockPos> original) {
        BlockPos own = original.call(x, y, z);
        var world = vs2port$getSheep().world;
        if (!world.isAirBlock(own.down())) return own;
        for (Vec3d at : ShipBlocksNearby.toNearbyShips(world, x, y + 0.1, z, 0.5)) {
            BlockPos there = new BlockPos(at);
            if (!world.isAirBlock(there.down())) return there;
        }
        return own;
    }
}

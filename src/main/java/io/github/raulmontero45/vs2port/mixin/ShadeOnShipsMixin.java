package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.ship.ShipBlocksNearby;
import net.minecraft.entity.monster.AbstractSkeleton;
import net.minecraft.entity.monster.EntityZombie;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Zombies and skeletons don't burn under the roof of a ship. */
@Mixin({EntityZombie.class, AbstractSkeleton.class})
public abstract class ShadeOnShipsMixin {

    @WrapOperation(method = "onLivingUpdate", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;canSeeSky(Lnet/minecraft/util/math/BlockPos;)Z"))
    private boolean vs2port$shade(World world, BlockPos pos, Operation<Boolean> original) {
        // One higher, because the deck someone stands on can be in the same block
        return original.call(world, pos) && ShipBlocksNearby.rainHeight(world, pos.up()).getY() <= pos.getY() + 1;
    }
}

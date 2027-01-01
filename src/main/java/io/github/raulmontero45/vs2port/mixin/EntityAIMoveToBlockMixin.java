package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.VS2Config;
import io.github.raulmontero45.vs2port.ship.ShipBlocksNearby;
import io.github.raulmontero45.vs2port.ship.ShipEntities;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityCreature;
import net.minecraft.entity.ai.EntityAIMoveToBlock;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.gen.Accessor;
import org.spongepowered.asm.mixin.injection.At;

/**
 * Villagers harvest fields on ships, and cats sit on chests there. VS2's MixinMoveToBlockGoal only makes them arrive, and
 * that already works here because of EntityMixin. This also makes them look for such blocks on the ship they are on.
 */
@Mixin(EntityAIMoveToBlock.class)
public abstract class EntityAIMoveToBlockMixin {

    @Accessor("creature") abstract EntityCreature vs2port$getCreature();

    /** Where the search starts, if not where the mob is. */
    @Unique private BlockPos vs2port$from;

    @WrapMethod(method = "searchForDestination")
    private boolean vs2port$searchShips(Operation<Boolean> original) {
        vs2port$from = null;
        if (original.call()) return true;
        if (!VS2Config.aiOnShips) return false;
        EntityCreature mob = vs2port$getCreature();
        try {
            for (Vec3d onShip : ShipBlocksNearby.toNearbyShips(mob.world, mob.posX, mob.posY + 0.1, mob.posZ, 1)) {
                vs2port$from = new BlockPos(onShip);
                if (original.call()) return true;
            }
        } finally {
            vs2port$from = null;
        }
        return false;
    }

    @WrapOperation(method = "searchForDestination", at = @At(value = "NEW", target = "(Lnet/minecraft/entity/Entity;)Lnet/minecraft/util/math/BlockPos;"))
    private BlockPos vs2port$startOnShip(Entity entity, Operation<BlockPos> original) { return vs2port$from == null ? original.call(entity) : vs2port$from; }

    @WrapOperation(method = "searchForDestination", at = @At(value = "INVOKE", target = "Lnet/minecraft/entity/EntityCreature;isWithinHomeDistanceFromPosition(Lnet/minecraft/util/math/BlockPos;)Z"))
    private boolean vs2port$homeOnShip(EntityCreature mob, BlockPos pos, Operation<Boolean> original) {
        return original.call(mob, vs2port$from == null ? pos : new BlockPos(ShipEntities.toWorld(mob.world, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5)));
    }
}

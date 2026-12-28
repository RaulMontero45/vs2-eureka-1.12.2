package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.ship.ShipEntities;
import io.github.raulmontero45.vs2port.ship.ShipPaths;
import net.minecraft.block.state.IBlockState;
import net.minecraft.pathfinding.PathNavigate;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(PathNavigate.class)
public abstract class PathNavigateMixin {

    /** Something may send a mob to a ship block, which the mob has to look for where the ship appears. */
    @WrapOperation(method = "getPathToXYZ", at = @At(value = "NEW", target = "(DDD)Lnet/minecraft/util/math/BlockPos;"))
    private BlockPos vs2port$goToShip(double x, double y, double z, Operation<BlockPos> original) {
        if (!CoreManager.isShipyard((int) Math.floor(x) >> 4, (int) Math.floor(z) >> 4)) return original.call(x, y, z);
        Vec3d at = ShipEntities.toWorld(((NavigatorAccessor) this).vs2port$getWorld(), x, y, z);
        return original.call(at.x, at.y, at.z);
    }

    @WrapOperation(method = "canEntityStandOnPos", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getBlockState(Lnet/minecraft/util/math/BlockPos;)Lnet/minecraft/block/state/IBlockState;"))
    private IBlockState vs2port$standOnShips(World world, BlockPos pos, Operation<IBlockState> original) {
        return ShipPaths.look(world, pos, original.call(world, pos));
    }
}

package io.github.raulmontero45.vs2port.mixin.client;

import net.minecraft.block.material.Material;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.raulmontero45.vs2port.ship.ShipBlocksNearby;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.renderer.ActiveRenderInfo;
import net.minecraft.entity.Entity;
import net.minecraft.init.Blocks;
import io.github.raulmontero45.vs2port.client.ShipClient;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;

/** Things look like under water when the camera is in water on a ship. From VS2's fluid_camera_fix. */
@Mixin(ActiveRenderInfo.class)
public abstract class ActiveRenderInfoMixin {

    @WrapMethod(method = "getBlockStateAtEntityViewpoint")
    private static IBlockState vs2port$inShipWater(World world, Entity entity, float part, Operation<IBlockState> original) {
        IBlockState state = original.call(world, entity, part);
        if (state.getMaterial() == Material.WATER && ShipClient.isCameraDry()) state = Blocks.AIR.getDefaultState();
        if (state.getMaterial().isLiquid()) return state;
        Vec3d eyes = ActiveRenderInfo.projectViewFromEntity(entity, part);
        for (Vec3d at : ShipBlocksNearby.toNearbyShips(world, eyes.x, eyes.y, eyes.z, 0.1)) {
            IBlockState onShip = world.getBlockState(new BlockPos(at));
            if (onShip.getMaterial().isLiquid()) return onShip;
        }
        return state;
    }
}

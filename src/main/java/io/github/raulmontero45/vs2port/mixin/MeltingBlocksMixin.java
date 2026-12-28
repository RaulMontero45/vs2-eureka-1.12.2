package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.ship.ShipWeather;
import net.minecraft.block.BlockIce;
import net.minecraft.block.BlockSnow;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.EnumSkyBlock;
import net.minecraft.world.World;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Lamps in the world melt snow and ice on ships. From VS2's class of the same name. */
@Mixin({BlockIce.class, BlockSnow.class})
public abstract class MeltingBlocksMixin {

    @WrapOperation(method = "updateTick", at = @At(value = "INVOKE", target = "Lnet/minecraft/world/World;getLightFor(Lnet/minecraft/world/EnumSkyBlock;Lnet/minecraft/util/math/BlockPos;)I"))
    private int vs2port$lampsNearShip(World world, EnumSkyBlock kind, BlockPos pos, Operation<Integer> original) { return ShipWeather.light(world, kind, pos, original.call(world, kind, pos)); }
}

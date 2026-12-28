package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import com.llamalad7.mixinextras.sugar.Local;
import io.github.raulmontero45.vs2port.CoreManager;
import io.github.raulmontero45.vs2port.ship.ShipEntities;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.ServerWorldEventHandler;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;

/** Players near a ship see the cracks that others make in it. */
@Mixin(ServerWorldEventHandler.class)
public abstract class ServerWorldEventHandlerMixin {

    @WrapOperation(method = "sendBlockBreakProgress", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/BlockPos;getX()I"))
    private int vs2port$x(BlockPos pos, Operation<Integer> original, @Local EntityPlayerMP player) { return original.call(vs2port$inWorld(pos, player)); }

    @WrapOperation(method = "sendBlockBreakProgress", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/BlockPos;getY()I"))
    private int vs2port$y(BlockPos pos, Operation<Integer> original, @Local EntityPlayerMP player) { return original.call(vs2port$inWorld(pos, player)); }

    @WrapOperation(method = "sendBlockBreakProgress", at = @At(value = "INVOKE", target = "Lnet/minecraft/util/math/BlockPos;getZ()I"))
    private int vs2port$z(BlockPos pos, Operation<Integer> original, @Local EntityPlayerMP player) { return original.call(vs2port$inWorld(pos, player)); }

    @Unique
    private static BlockPos vs2port$inWorld(BlockPos pos, EntityPlayerMP player) {
        if (!CoreManager.isShipyard(pos.getX() >> 4, pos.getZ() >> 4)) return pos;
        return new BlockPos(ShipEntities.toWorld(player.world, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5));
    }
}

package io.github.raulmontero45.vs2port.mixin.client;

import io.github.raulmontero45.vs2port.client.ShipRenderer;
import net.minecraft.client.renderer.RenderGlobal;
import net.minecraft.client.renderer.culling.ICamera;
import net.minecraft.entity.Entity;
import net.minecraft.util.BlockRenderLayer;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/** Draws the ships together with the world, so that water, glass and fog look right on both. */
@Mixin(RenderGlobal.class)
public abstract class RenderGlobalMixin {

    @Inject(method = "renderBlockLayer(Lnet/minecraft/util/BlockRenderLayer;DILnet/minecraft/entity/Entity;)I", at = @At("RETURN"))
    private void vs2port$drawShips(BlockRenderLayer layer, double partialTicks, int pass, Entity camera, CallbackInfoReturnable<Integer> cir) {
        ShipRenderer.INSTANCE.drawLayer(layer, camera, partialTicks);
    }

    @Inject(method = "renderEntities", at = @At("RETURN"))
    private void vs2port$drawShipTileEntities(Entity camera, ICamera culling, float partialTicks, CallbackInfo ci) {
        ShipRenderer.INSTANCE.drawTileEntities(camera, partialTicks);
    }
}

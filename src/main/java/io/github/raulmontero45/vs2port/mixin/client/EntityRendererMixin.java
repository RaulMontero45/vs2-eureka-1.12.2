package io.github.raulmontero45.vs2port.mixin.client;

import io.github.raulmontero45.vs2port.client.ShipAim;
import io.github.raulmontero45.vs2port.ship.Ships;
import net.minecraft.client.Minecraft;
import net.minecraft.client.renderer.EntityRenderer;
import net.minecraft.util.math.RayTraceResult;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.valkyrienskies.core.api.ships.Ship;

@Mixin(EntityRenderer.class)
public abstract class EntityRendererMixin {

    /** Using a block needs the point on the block itself, for example to know which half of it was clicked. */
    @Inject(method = "getMouseOver", at = @At("RETURN"))
    private void vs2port$aimAtShipBlock(float partialTicks, CallbackInfo ci) {
        Minecraft mc = Minecraft.getMinecraft();
        ShipAim.findHanging(mc, partialTicks);
        RayTraceResult aim = mc.objectMouseOver;
        if (mc.world == null || aim == null || aim.typeOfHit != RayTraceResult.Type.BLOCK) return;
        Ship ship = Ships.owning(mc.world, aim.getBlockPos());
        if (ship != null) aim.hitVec = Ships.transform(Ships.worldToShip(ship), aim.hitVec);
    }
}

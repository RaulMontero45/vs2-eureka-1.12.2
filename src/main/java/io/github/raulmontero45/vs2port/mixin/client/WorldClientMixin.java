package io.github.raulmontero45.vs2port.mixin.client;

import io.github.raulmontero45.vs2port.client.ShipEffects;
import net.minecraft.client.multiplayer.WorldClient;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(WorldClient.class)
public abstract class WorldClientMixin {

    /** Torches burn and furnaces crackle on ships too. */
    @Inject(method = "doVoidFogParticles", at = @At("TAIL"))
    private void vs2port$animateShips(int x, int y, int z, CallbackInfo ci) { ShipEffects.animate((WorldClient) (Object) this); }
}

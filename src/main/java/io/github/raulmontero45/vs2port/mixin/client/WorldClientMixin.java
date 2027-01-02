package io.github.raulmontero45.vs2port.mixin.client;

import net.minecraft.util.math.MathHelper;
import net.minecraft.entity.Entity;
import java.util.Set;
import java.util.ArrayList;
import io.github.raulmontero45.vs2port.client.ShipEffects;
import io.github.raulmontero45.vs2port.ship.ShipMachines;
import net.minecraft.block.state.IBlockState;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.init.Blocks;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

@Mixin(WorldClient.class)
public abstract class WorldClientMixin {

    /** When the game stutters, a block that a piston moved may arrive before the push, and would end up around the player. */
    @Inject(method = "invalidateRegionAndSetBlock", at = @At("HEAD"))
    private void vs2port$pushFirst(BlockPos pos, IBlockState state, CallbackInfoReturnable<Boolean> cir) {
        if (state.getBlock() != Blocks.PISTON_EXTENSION) ShipMachines.finishPush((WorldClient) (Object) this, pos);
    }

    /**
     * Entities wait here for their chunk. The game only tries ten per tick, always the same ones, and never forgets those that are gone.
     * After a few ships with item frames on them were gone, new ones stayed invisible.
     */
    @Inject(method = "tick", at = @At("HEAD"))
    private void vs2port$letEntitiesIn(CallbackInfo ci) {
        WorldClient world = (WorldClient) (Object) this;
        Set<Entity> waiting = ((WorldClientAccessor) world).vs2port$getWaitingEntities();
        if (waiting.isEmpty()) return;
        for (Entity entity : new ArrayList<>(waiting)) {
            if (entity.isDead) waiting.remove(entity);
            else if (world.getChunkProvider().getLoadedChunk(MathHelper.floor(entity.posX / 16), MathHelper.floor(entity.posZ / 16)) != null) {
                waiting.remove(entity);
                if (!world.loadedEntityList.contains(entity)) world.spawnEntity(entity);
            }
        }
    }

    /** Torches burn and furnaces crackle on ships too. */
    @Inject(method = "doVoidFogParticles", at = @At("TAIL"))
    private void vs2port$animateShips(int x, int y, int z, CallbackInfo ci) { ShipEffects.animate((WorldClient) (Object) this); }
}

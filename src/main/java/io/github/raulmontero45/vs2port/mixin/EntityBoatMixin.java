package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.ModifyReturnValue;
import io.github.raulmontero45.vs2port.ship.ShipBlocksNearby;
import net.minecraft.entity.item.EntityBoat;
import net.minecraft.util.math.BlockPos;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(EntityBoat.class)
public abstract class EntityBoatMixin {

    /** A boat on deck is on land, and doesn't slide as if it flew. */
    @ModifyReturnValue(method = "getBoatGlide", at = @At("RETURN"))
    private float vs2port$slideOnDeck(float glide) {
        if (glide > 0) return glide;
        EntityBoat self = (EntityBoat) (Object) this;
        BlockPos deck = ShipBlocksNearby.standingOn(self.world, self.posX, self.getEntityBoundingBox().minY - 0.05, self.posZ);
        if (deck == null) return glide;
        var state = self.world.getBlockState(deck);
        return state.getMaterial().blocksMovement() ? state.getBlock().getSlipperiness(state, self.world, deck, self) : glide;
    }
}

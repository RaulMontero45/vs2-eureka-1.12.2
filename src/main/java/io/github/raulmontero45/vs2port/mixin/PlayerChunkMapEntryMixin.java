package io.github.raulmontero45.vs2port.mixin;

import com.google.common.base.Predicate;
import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import io.github.raulmontero45.vs2port.CoreManager;
import net.minecraft.entity.player.EntityPlayerMP;
import net.minecraft.server.management.PlayerChunkMapEntry;
import net.minecraft.util.math.ChunkPos;
import org.spongepowered.asm.mixin.Mixin;

/** Plants grow and fire spreads on ships that someone sees. From VS2's tick_ship_chunks. */
@Mixin(PlayerChunkMapEntry.class)
public abstract class PlayerChunkMapEntryMixin {

    @WrapMethod(method = "hasPlayerMatchingInRange")
    private boolean vs2port$tickShips(double range, Predicate<EntityPlayerMP> who, Operation<Boolean> original) {
        ChunkPos pos = ((PlayerChunkMapEntry) (Object) this).getPos();
        return original.call(range, who) || CoreManager.isShipyard(pos.x, pos.z) && ((PlayerChunkMapEntry) (Object) this).hasPlayerMatching(who);
    }
}

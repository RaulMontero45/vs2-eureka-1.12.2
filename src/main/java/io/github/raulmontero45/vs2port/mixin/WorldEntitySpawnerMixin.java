package io.github.raulmontero45.vs2port.mixin;

import io.github.raulmontero45.vs2port.VS2Config;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.ship.ShipBlocksNearby;
import java.util.ArrayList;
import net.minecraft.world.WorldEntitySpawner;
import net.minecraft.world.WorldServer;
import com.llamalad7.mixinextras.sugar.Local;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

/** Mobs also appear on ships. The game only looks at the chunks around players, and VS2 adds those of all loaded ships. */
@Mixin(WorldEntitySpawner.class)
public abstract class WorldEntitySpawnerMixin {

    @WrapOperation(method = "findChunksForSpawning", at = @At(value = "INVOKE", remap = false, target = "Lcom/google/common/collect/Lists;newArrayList(Ljava/lang/Iterable;)Ljava/util/ArrayList;"))
    private ArrayList<Object> vs2port$addShips(Iterable<Object> chunks, Operation<ArrayList<Object>> original, @Local(argsOnly = true) WorldServer world) {
        ArrayList<Object> all = original.call(chunks);
        if (VS2Config.allowMobSpawns) all.addAll(ShipBlocksNearby.shipChunksWithPlayers(world));
        return all;
    }
}

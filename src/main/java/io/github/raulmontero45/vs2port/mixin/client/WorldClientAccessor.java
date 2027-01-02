package io.github.raulmontero45.vs2port.mixin.client;

import java.util.Set;
import net.minecraft.client.multiplayer.WorldClient;
import net.minecraft.entity.Entity;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

@Mixin(WorldClient.class)
public interface WorldClientAccessor {
    @Accessor("entitySpawnQueue") Set<Entity> vs2port$getWaitingEntities();
}

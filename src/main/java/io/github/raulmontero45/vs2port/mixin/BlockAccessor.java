package io.github.raulmontero45.vs2port.mixin;

import net.minecraft.block.Block;
import net.minecraft.block.SoundType;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Invoker;

@Mixin(Block.class)
public interface BlockAccessor {
    @Invoker("setSoundType") Block vs2port$setSound(SoundType sound);
}

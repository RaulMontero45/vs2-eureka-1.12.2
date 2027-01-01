package io.github.raulmontero45.vs2port.mixin;

import net.minecraft.world.chunk.storage.RegionFileCache;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.Constant;
import org.spongepowered.asm.mixin.injection.ModifyConstant;

/** With more files than this, the game closes all of them and starts again, which takes minutes when a world with many ships is saved. */
@Mixin(RegionFileCache.class)
public abstract class RegionFileCacheMixin {

    private static final int MOST = 1024;

    @ModifyConstant(method = {"createOrLoadRegionFile", "getRegionFileIfExists"}, constant = @Constant(intValue = 256))
    private static int vs2port$keepOpen(int most) { return MOST; }
}

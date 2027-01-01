package io.github.raulmontero45.vs2port.mixin;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.llamalad7.mixinextras.injector.wrapoperation.WrapOperation;
import io.github.raulmontero45.vs2port.ship.FileErrors;
import java.io.IOException;
import net.minecraft.world.chunk.storage.RegionFile;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.injection.At;

@Mixin(RegionFile.class)
public abstract class RegionFileMixin {

    /** The game goes on as if nothing was in a file that it can't open. */
    private boolean vs2port$broken;

    @WrapOperation(method = "<init>", at = @At(value = "INVOKE", target = "Ljava/io/IOException;printStackTrace()V", remap = false))
    private void vs2port$notOpened(IOException error, Operation<Void> original) {
        vs2port$broken = true;
        original.call(error);
    }

    /** For such a file nobody knows, so say yes. Then {@code ShipCheck} notices that a chunk should have been there. */
    @WrapMethod(method = "isChunkSaved")
    private boolean vs2port$perhapsSaved(int x, int z, Operation<Boolean> original) { return vs2port$broken || original.call(x, z); }

    @WrapOperation(method = "write(II[BI)V", at = @At(value = "INVOKE", target = "Ljava/io/IOException;printStackTrace()V", remap = false))
    private void vs2port$notWritten(IOException error, Operation<Void> original) {
        FileErrors.happened();
        original.call(error);
    }
}

package io.github.raulmontero45.vs2port.api;

import java.util.List;
import java.util.function.Consumer;
import net.minecraft.block.state.IBlockState;
import org.joml.primitives.AABBic;
import org.valkyrienskies.core.api.physics.blockstates.LiquidState;
import org.valkyrienskies.core.api.physics.blockstates.SolidBlockShape;
import org.valkyrienskies.core.api.physics.blockstates.SolidState;

/**
 * Gives blocks a shape of their own in the physics, instead of the one that players bump into. VS2's RegisterBlockStateEvent.
 * What is registered here comes before everything else, except that the weight stays the block's usual one.
 * Boxes count in sixteenths of a block and include both ends, so a full block goes from 0 to 15.
 */
public interface BlockStateRegistry {
    LiquidState.Builder newLiquidStateBuilder();
    SolidState.Builder newSolidStateBuilder();

    /** A shape made of these boxes, with the points where it touches others. Null if the core can't make one of them. Not in VS2's event. */
    SolidBlockShape shapeOf(List<AABBic> boxes);

    default LiquidState buildLiquidState(Consumer<LiquidState.Builder> with) {
        LiquidState.Builder builder = newLiquidStateBuilder();
        with.accept(builder);
        return builder.build();
    }

    default SolidState buildSolidState(Consumer<SolidState.Builder> with) {
        SolidState.Builder builder = newSolidStateBuilder();
        with.accept(builder);
        return builder.build();
    }

    void register(IBlockState state, SolidState solidState);
    void register(IBlockState state, LiquidState liquidState);

    /** Both in the same block, for example something solid that stands in water. */
    void register(IBlockState state, LiquidState liquidState, SolidState solidState);
}

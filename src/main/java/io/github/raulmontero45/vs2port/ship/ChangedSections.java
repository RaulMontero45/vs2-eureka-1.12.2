package io.github.raulmontero45.vs2port.ship;

import java.util.LinkedHashSet;
import java.util.Set;
import net.minecraft.util.math.BlockPos;
import net.minecraft.world.World;
import net.minecraft.world.chunk.Chunk;
import org.valkyrienskies.core.internal.VsiCore;
import org.valkyrienskies.core.internal.world.VsiShipWorld;

/**
 * Tells the core's search for closed rooms about changed blocks of ships. The core has to be forced: it ignores single
 * changes unless its unfinished enableWorldConnectivity is on, also on ships. VS2 forces it the same way after assembling.
 */
public final class ChangedSections {

    private final Set<BlockPos> sections = new LinkedHashSet<>();

    public void add(BlockPos pos) { sections.add(new BlockPos(pos.getX() >> 4, pos.getY() >> 4, pos.getZ() >> 4)); }

    /** Once per tick, because many blocks can change at the same time. */
    public void send(VsiCore core, BlockPhysics blocks, World world, VsiShipWorld ships) {
        if (sections.isEmpty()) return;
        for (BlockPos pos : sections) {
            Chunk chunk = world.getChunkProvider().getLoadedChunk(pos.getX(), pos.getZ());
            if (chunk == null) continue;
            ships.forceUpdateConnectivityChunk(ShipServer.dimensionId(world), pos.getX(), pos.getY(), pos.getZ(), WorldTerrain.section(core, blocks, chunk, pos.getY()));
        }
        sections.clear();
    }

    public void clear() { sections.clear(); }
}

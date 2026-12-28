package io.github.raulmontero45.vs2port.ship;

import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import org.valkyrienskies.core.internal.VsiCore;
import org.valkyrienskies.core.internal.world.VsiPipeline;

/** Keeps where the ships are in the world's data folder. Their blocks are saved by the game, like any other chunk. */
public final class ShipSave extends WorldSavedData {

    private static final String NAME = "vs2port_ships";
    private static final String KEY = "vs_pipeline";

    private byte[] loaded;
    private VsiCore core;
    private VsiPipeline pipeline;

    /** The game creates this through reflection when it finds a saved file. */
    public ShipSave(String name) {
        super(name);
    }

    static VsiPipeline load(VsiCore core, World overworld) {
        MapStorage storage = overworld.getMapStorage();
        ShipSave save = (ShipSave) storage.getOrLoadData(ShipSave.class, NAME);
        if (save == null) {
            if (overworld.getSaveHandler().getMapFileFromName(NAME).exists()) {
                // Starting without the ships would overwrite them at the next save
                throw new IllegalStateException("Could not read this world's ships, see the error above. File: "
                    + overworld.getSaveHandler().getMapFileFromName(NAME));
            }
            save = new ShipSave(NAME);
            storage.setData(NAME, save);
        }
        save.core = core;
        save.pipeline = save.loaded == null ? core.newPipeline() : core.newPipeline(save.loaded);
        save.loaded = null;
        return save.pipeline;
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        loaded = nbt.getByteArray(KEY);
    }

    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        nbt.setByteArray(KEY, core.serializePipeline(pipeline));
        return nbt;
    }

    /** Ships move all the time, so every save has to include them. */
    @Override
    public boolean isDirty() { return pipeline != null; }
}

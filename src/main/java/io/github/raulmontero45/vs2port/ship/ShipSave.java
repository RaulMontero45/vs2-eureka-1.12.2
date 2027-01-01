package io.github.raulmontero45.vs2port.ship;

import io.github.raulmontero45.vs2port.CoreManager;
import org.valkyrienskies.core.api.ships.ServerShip;
import java.util.List;
import net.minecraft.nbt.NBTTagList;
import net.minecraft.nbt.NBTTagLong;
import net.minecraft.nbt.NBTBase;
import io.github.raulmontero45.vs2port.VS2Port;
import java.io.File;
import java.io.FileInputStream;
import java.io.FileOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import net.minecraft.nbt.CompressedStreamTools;
import net.minecraft.nbt.NBTTagCompound;
import net.minecraft.world.World;
import net.minecraft.world.storage.MapStorage;
import net.minecraft.world.storage.WorldSavedData;
import org.valkyrienskies.core.internal.VsiCore;
import org.valkyrienskies.core.internal.world.VsiPipeline;

/**
 * Keeps where the ships are in the world's data folder. Their blocks are saved by the game, like any other chunk.
 * <p>
 * The game writes over the old file, so one that is stopped in the middle leaves half a file, and without it a world would lose all
 * ships. That is why each save first goes to a second file, which is complete at all times.
 */
public final class ShipSave extends WorldSavedData {

    private static final String NAME = "vs2port_ships";
    private static final String COPY = NAME + "_backup";
    private static final String KEY = "vs_pipeline";

    /** Ships whose blocks are in the world already. They only still exist for the players to see, and must not come back. */
    private static final String LANDED = "landed";

    /** Counts the saves, to tell which of the two files is newer. */
    private static final String NUMBER = "save";

    private static volatile boolean saved;

    private NBTTagCompound loaded;
    private VsiCore core;
    private VsiPipeline pipeline;
    private File copy;
    private long number;

    /** The game creates this through reflection when it finds a saved file. */
    public ShipSave(String name) {
        super(name);
    }

    static VsiPipeline load(VsiCore core, World overworld) {
        MapStorage storage = overworld.getMapStorage();
        File file = overworld.getSaveHandler().getMapFileFromName(NAME);
        File copy = overworld.getSaveHandler().getMapFileFromName(COPY);
        ShipSave save = (ShipSave) storage.getOrLoadData(ShipSave.class, NAME);
        NBTTagCompound second = contents(copy);
        long number = save == null || save.loaded == null ? 0 : save.loaded.getLong(NUMBER);
        long secondNumber = second == null ? 0 : second.getLong(NUMBER);
        VsiPipeline pipeline = null;
        if (save != null && secondNumber > number) {
            // The copy is written first. So the game could not write the file itself, or was stopped right before that
            VS2Port.LOGGER.warn("{} is older than its copy, so the copy is used", file);
            pipeline = read(core, second, copy);
        }
        if (pipeline == null && save != null) pipeline = read(core, save.loaded, file);
        if (pipeline == null && (file.exists() || copy.exists())) {
            VS2Port.LOGGER.error("This world's ships could not be read from {}. Trying the copy, {}", file, copy);
            pipeline = read(core, second, copy);
            // Starting without the ships would overwrite them at the next save
            if (pipeline == null) throw new IllegalStateException("Could not read this world's ships, see the errors above. Put back " + file
                + " from a backup of the world. If you have none, delete it and " + copy.getName() + " to play on without the ships.");
            keepDamaged(file);
            VS2Port.LOGGER.warn("The ships are back, from the last complete save");
        }
        if (save == null) {
            save = new ShipSave(NAME);
            storage.setData(NAME, save);
        }
        save.core = core;
        save.number = Math.max(number, secondNumber);
        save.copy = copy;
        save.pipeline = pipeline == null ? core.newPipeline() : pipeline;
        save.loaded = null;
        return save.pipeline;
    }

    /** Null if there is nothing in it that the core understands. */
    private static VsiPipeline read(VsiCore core, NBTTagCompound data, File from) {
        if (data == null || data.getByteArray(KEY).length == 0) return null;
        try {
            VsiPipeline pipeline = core.newPipeline(data.getByteArray(KEY));
            for (NBTBase id : data.getTagList(LANDED, 4)) {
                ServerShip ship = pipeline.getShipWorld().getAllShips().getById(((NBTTagLong) id).getLong());
                if (ship != null) core.deleteShips(pipeline.getShipWorld(), List.of(ship));
            }
            return pipeline;
        } catch (Exception e) {
            // Also IOException, which the core throws without declaring it
            VS2Port.LOGGER.error("The ships in {} are damaged, or from another version of vs-core", from, e);
            return null;
        }
    }

    private static NBTTagCompound contents(File file) {
        if (!file.exists()) return null;
        try (FileInputStream in = new FileInputStream(file)) {
            return CompressedStreamTools.readCompressed(in).getCompoundTag("data");
        } catch (IOException | RuntimeException e) {
            VS2Port.LOGGER.error("Could not read {}", file, e);
            return null;
        }
    }

    /** In case someone can still get something out of it. */
    private static void keepDamaged(File file) {
        if (!file.exists()) return;
        try {
            Files.copy(file.toPath(), new File(file.getPath() + ".damaged").toPath(), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            VS2Port.LOGGER.warn("Could not keep the damaged file", e);
        }
    }

    @Override
    public void readFromNBT(NBTTagCompound nbt) {
        loaded = nbt;
    }

    /** Whether the last save is complete in at least one file. */
    static boolean isSaved() { return saved; }

    /** The game calls this right before it opens the file to write over it. */
    @Override
    public NBTTagCompound writeToNBT(NBTTagCompound nbt) {
        nbt.setByteArray(KEY, core.serializePipeline(pipeline));
        NBTTagList landed = new NBTTagList();
        ShipServer ships = CoreManager.ships();
        if (ships != null) for (long id : ships.newShips().landing()) landed.appendTag(new NBTTagLong(id));
        nbt.setTag(LANDED, landed);
        nbt.setLong(NUMBER, ++number);
        saved = false;
        File next = new File(copy.getPath() + ".new");
        try {
            NBTTagCompound all = new NBTTagCompound();
            all.setTag("data", nbt);
            try (FileOutputStream out = new FileOutputStream(next)) {
                CompressedStreamTools.writeCompressed(all, out);
            }
            // The stream is closed by the game's method, so open it again to be sure that it is on the disk
            try (FileOutputStream out = new FileOutputStream(next, true)) { out.getFD().sync(); }
            Files.move(next.toPath(), copy.toPath(), StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.ATOMIC_MOVE);
            saved = true;
        } catch (IOException e) {
            // Such as a full disk. The copy from before stays
            VS2Port.LOGGER.error("Could not save a copy of the ships", e);
        }
        return nbt;
    }

    /** Ships move all the time, so every save has to include them. */
    @Override
    public boolean isDirty() { return pipeline != null; }
}

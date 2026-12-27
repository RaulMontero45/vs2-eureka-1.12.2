package io.github.raulmontero45.vs2port;

import io.github.raulmontero45.vs2port.core.CoreHooks;
import io.github.raulmontero45.vs2port.core.DropTest;
import java.nio.file.Path;
import java.util.Collections;
import java.util.function.Consumer;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.fml.common.eventhandler.SubscribeEvent;
import net.minecraftforge.fml.common.gameevent.TickEvent;
import org.valkyrienskies.core.internal.VsiCore;
import org.valkyrienskies.core.internal.VsiCoreFactory;
import org.valkyrienskies.core.internal.physics.blockstates.VsiBlockState;

/** Owns the one vs-core instance and ticks what runs on it. */
public final class CoreManager {

    private static VsiCore core;
    private static VsiBlockState fullCube;
    private static DropTest dropTest;
    private static Consumer<Boolean> onResult;

    private CoreManager() { }

    static void start(boolean client, Path configDir) {
        CoreHooks hooks = new CoreHooks(client, configDir, () -> null);
        VsiCoreFactory factory = VsiCoreFactory.getInstance();
        core = client ? factory.newVsCoreClient(hooks) : factory.newVsCoreServer(hooks);
        // Milestone 2 replaces this with every block in the game
        fullCube = DropTest.fullCube(core);
        core.registerBlockStates(Collections.singletonList(fullCube));
        MinecraftForge.EVENT_BUS.register(new CoreManager());
        VS2Port.LOGGER.info("vs-core started ({})", core.getClass().getName());
        if (client && Boolean.getBoolean("vs2port.autotest")) AutoTest.register();
    }

    /** Returns false if a test is already running. Server thread only. */
    static boolean startDropTest(Consumer<String> output, Consumer<Boolean> result) {
        if (dropTest != null) return false;
        onResult = result;
        dropTest = new DropTest(core, fullCube, line -> {
            VS2Port.LOGGER.info("[drop test] {}", line);
            output.accept(line);
        });
        return true;
    }

    static void stopDropTest() {
        if (dropTest != null) dropTest.close();
        dropTest = null;
    }

    @SubscribeEvent
    public void onServerTick(TickEvent.ServerTickEvent event) {
        if (event.phase != TickEvent.Phase.END || dropTest == null) return;
        Boolean result = dropTest.tick();
        if (result == null) return;
        dropTest = null;
        onResult.accept(result);
    }
}

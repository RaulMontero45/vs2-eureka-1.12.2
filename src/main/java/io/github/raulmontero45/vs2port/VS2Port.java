package io.github.raulmontero45.vs2port;

import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppingEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Mod entry point. Must not mention vs-core classes, so that it can still load and explain when they are missing. */
@Mod(modid = "@{MOD_ID}", name = "@{MOD_NAME}", version = "@{MOD_VERSION}")
public class VS2Port {

    public static final Logger LOGGER = LogManager.getLogger("VS2 Port");
    public static final String CORE_URL = "https://github.com/RaulMontero45/vs2-1.12.2#installing";

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        if (!isCorePresent()) {
            LOGGER.fatal("vs-core is missing. Get it here: {}", CORE_URL);
            if (event.getSide().isClient()) MissingCoreScreen.show();
            throw new IllegalStateException("vs-core is missing. Get it here: " + CORE_URL);
        }
        CoreManager.start(event.getSide().isClient(), event.getModConfigurationDirectory().toPath().resolve("vs2port"));
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        event.registerServerCommand(new DropTestCommand());
    }

    @Mod.EventHandler
    public void serverStopping(FMLServerStoppingEvent event) {
        CoreManager.stopDropTest();
    }

    private static boolean isCorePresent() {
        for (String name : new String[] {"api.VsCoreApi", "internal.VsiCoreFactory", "impl.program.VsiCoreFactoryImpl"}) {
            try {
                Class.forName("org.valkyrienskies.core." + name, false, VS2Port.class.getClassLoader());
            } catch (ClassNotFoundException | LinkageError e) {
                LOGGER.error("Could not load part of vs-core", e);
                return false;
            }
        }
        return true;
    }
}

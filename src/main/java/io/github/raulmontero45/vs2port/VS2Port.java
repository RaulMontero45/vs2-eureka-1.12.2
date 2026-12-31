package io.github.raulmontero45.vs2port;

import io.github.raulmontero45.vs2port.block.SphereEntity;
import io.github.raulmontero45.vs2port.ship.ShipSeat;
import net.minecraft.util.ResourceLocation;
import net.minecraftforge.fml.common.registry.EntityRegistry;
import kotlin.KotlinVersion;
import net.minecraftforge.fml.common.Mod;
import net.minecraftforge.fml.common.event.FMLPreInitializationEvent;
import net.minecraftforge.fml.common.event.FMLServerStartingEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppedEvent;
import net.minecraftforge.fml.common.event.FMLServerStoppingEvent;
import org.apache.logging.log4j.LogManager;
import org.apache.logging.log4j.Logger;

/** Mod entry point. Must not mention vs-core classes, so that it can still load and explain when they are missing. */
@Mod(modid = "@{MOD_ID}", name = "@{MOD_NAME}", version = "@{MOD_VERSION}")
public class VS2Port {

    public static final Logger LOGGER = LogManager.getLogger("VS2 Port");
    private static final String INSTALL_URL = "https://github.com/RaulMontero45/vs2-eureka-1.12.2#installing";

    @Mod.EventHandler
    public void preInit(FMLPreInitializationEvent event) {
        boolean client = event.getSide().isClient();
        if (!isKotlinNewEnough()) {
            fail(client, "Another mod's old Kotlin was loaded first",
                "Keep the original file name of the VS2 Port jar, starting with 0-. See:");
        }
        if (!isCorePresent()) {
            fail(client, "Valkyrien Skies' vs-core is missing", "Put the four vs-core jars in your mods folder. Get them here:");
        }
        EntityRegistry.registerModEntity(new ResourceLocation("vs2port", "ship_seat"), ShipSeat.class, "vs2port.ship_seat", 0, this, 80, 20, false);
        EntityRegistry.registerModEntity(new ResourceLocation("vs2port", "vs_physics_entity"), SphereEntity.class, "vs2port.vs_physics_entity", 1, this, 160, 1, false);
        CoreManager.start(client, event.getModConfigurationDirectory().toPath().resolve("vs2port"));
    }

    private static void fail(boolean client, String title, String help) {
        LOGGER.fatal("{}. {} {}", title, help, INSTALL_URL);
        if (client) StartupErrorScreen.show(title, help, INSTALL_URL);
        throw new IllegalStateException(title + ". " + help + " " + INSTALL_URL);
    }

    /**
     * vs-core needs Kotlin 2.1, which our jar contains. Forgelin contains Kotlin 1.3.50, and whichever jar loads first
     * wins. See {@link EarlyLoader} for how ours does.
     */
    private static boolean isKotlinNewEnough() {
        try {
            LOGGER.info("Using Kotlin {}", KotlinVersion.CURRENT);
            return KotlinVersion.CURRENT.isAtLeast(2, 1);
        } catch (LinkageError e) {
            LOGGER.error("Could not load Kotlin", e);
            return false;
        }
    }

    @Mod.EventHandler
    public void serverStarting(FMLServerStartingEvent event) {
        event.registerServerCommand(new ShipCommand());
        event.registerServerCommand(new VsCommand());
    }

    @Mod.EventHandler
    public void serverStopping(FMLServerStoppingEvent event) { CoreManager.shipsStopping(); }

    @Mod.EventHandler
    public void serverStopped(FMLServerStoppedEvent event) {
        CoreManager.stopShips();
    }

    private static boolean isCorePresent() {
        for (String name : new String[] {
            "api.VsCoreApi", "util.AABBdUtilKt", "internal.VsiCoreFactory", "impl.program.VsiCoreFactoryImpl"
        }) {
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

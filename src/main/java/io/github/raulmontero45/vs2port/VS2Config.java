package io.github.raulmontero45.vs2port;

import net.minecraftforge.common.config.Config;

/** VS2's settings, as far as this port has what they change. The game reads them from config/vs2port.cfg when it starts. */
@Config(modid = "vs2port")
public final class VS2Config {

    private VS2Config() { }

    @Config.Comment("Enable/Disable Connectivity (Experimental). Keeps the air in closed rooms of ships below the water surface dry")
    public static boolean enableConnectivity = false;

    @Config.Comment("Enable/Disable Block Edge Connectivity (WARNING! May significantly increase memory usage)")
    public static boolean enableBlockEdgeConnectivity = true;

    @Config.Comment("Enable/Disable Block Corner Connectivity (WARNING! May significantly increase memory usage)")
    public static boolean enableBlockCornerConnectivity = false;

    @Config.Comment("Enable client connectivity; increases client load, but allows for client-sided sealed space visuals, like occluding water in a submarine. Needed together with enableConnectivity")
    public static boolean enableClientConnectivity = false;

    @Config.Comment("Grace period before a player's camera is no longer considered to be within a sealed area")
    public static int sealedAreaCameraGracePeriod = 2;

    @Config.Comment("Enable/Disable Drag on all bodies")
    public static boolean enableDrag = true;

    @Config.Comment("Enable/Disable Lift on all bodies")
    public static boolean enableLift = true;

    @Config.Comment("The drag coefficient used to represent a solid 1x1x1 cube. This is an exaggerated value by default due to the scale of builds in MC")
    public static double dragCoefficient = 2.18;

    @Config.Comment("A static multiplier applied to drag forces. Useful for when your configured masses are higher/lower than the default")
    public static double dragMultiplier = 10;

    @Config.Comment("A static multiplier applied to lift forces. Useful for when your configured masses are higher/lower than the default")
    public static double liftMultiplier = 10;

    @Config.Comment("Bias towards up/gravity for lift. Makes things act more arcade-y, but can cause loop-de-looping. Range: 0.0 (no bias) to 1.0 (full bias), but best between 0.3 and 0.7")
    public static double biasFactor = 0.3;

    @Config.Comment("Ship load distance in blocks")
    public static double shipLoadDistance = 128;

    @Config.Comment("Ship unload distance in blocks")
    public static double shipUnloadDistance = 196;

    @Config.Comment("By default, the server checks that player movement is legal. Players on ships move illegally, so this option disables that check near ships")
    public static boolean enableMovementChecks = false;

    @Config.Comment("If true, when a player disconnects, their position on the ship is saved such that if the ship is moved, when they reconnect they will be teleported to the same position in the ship as they left, instead of being left behind")
    public static boolean teleportReconnectedPlayers = true;

    @Config.Comment("If true, when a mob gets unloaded, its position on a ship is saved such that if the ship is moved, when the mob loads back in it will be teleported to the same position in the ship")
    public static boolean saveMobsPositionOnShip = true;

    @Config.Comment("If true, prevents water and other fluids from flowing out of the ship's bounding box")
    public static boolean preventFluidEscapingShip = true;

    @Config.Comment("If true, prevents vines from growing beyond the ship's bounding box")
    public static boolean preventVinesEscapingShip = true;

    @Config.Comment("Blast force in newtons of a TNT explosion at the center of the explosion")
    public static double explosionBlastForce = 500000;

    @Config.Comment("Allow natural mob spawning on ships")
    public static boolean allowMobSpawns = true;

    @Config.Comment("Allow rudimentary pathfinding on ships")
    public static boolean aiOnShips = true;

    @Config.Comment("Default mass for blocks that do not have it defined in code")
    public static double defaultBlockMass = 1000;

    @Config.Comment("Default elasticity coefficient for blocks. Higher values make blocks more bouncy")
    public static double defaultBlockElasticity = 0.3;

    @Config.Comment("Default friction coefficient for blocks. Lower values make blocks more slippery")
    public static double defaultBlockFriction = 0.5;

    public static boolean isConnectivityEnabled(boolean client) { return enableConnectivity && (!client || enableClientConnectivity); }
}

package io.github.raulmontero45.vs2port;

import net.minecraftforge.common.config.Config;

/** VS2's settings, as far as this port has what they change. The game reads them from config/vs2port.cfg when it starts. */
@Config(modid = "vs2port")
public final class VS2Config {

    private VS2Config() { }

    @Config.Comment("Enable/Disable Connectivity (Experimental). Keeps the air in closed rooms of ships below the water surface dry")
    public static boolean enableConnectivity = false;

    @Config.Comment("Enable/Disable Splitting (Experimental). Parts that break off a ship become ships of their own. Needs enableConnectivity")
    public static boolean enableSplitting = false;

    @Config.Comment("The default grace timer for splitting. A split won't occur after a block break at a position until this many ticks have passed")
    public static int defaultSplitGraceTimer = 2;

    @Config.Comment("If true, enables buoyancy from serverside air pockets. Needs enableConnectivity")
    public static boolean enablePocketBuoyancy = false;

    @Config.Comment("Buoyancy factor added per cubic meter of air pocket inside a ship")
    public static double buoyancyFactorPerPocketVolume = 0.05;

    @Config.Comment("The physics engine: KRUNCH_CLASSIC, KRUNCH_PHYSX or KRUNCH_JOLT")
    public static String physicsBackend = "KRUNCH_CLASSIC";

    @Config.Comment("Ships with more blocks than this get a simpler shape for collisions. -1 turns that off")
    public static int lodDetail = 8192;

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

    @Config.Comment("By default, the server checks that players only reach blocks and entities nearby. On extremely large ships that can refuse blocks that are close enough. Turning it off lets cheaters break blocks from far away")
    public static boolean enableInteractDistanceChecks = true;

    @Config.Comment({"Air and gravity of each dimension, as: dimension, height where the air ends, sea level, gravity in x, y and z.", "Other dimensions get 962, 63, 0, -10, 0. Players need the same settings as their server"})
    public static String[] dimensionParameters = {"0, 2000, 62, 0, -10, 0", "-1, 256, 31, 0, -10, 0", "1, -1, 0, 0, -10, 0"};

    @Config.Comment("If true, teleportation into the shipyard is redirected to the ship it belongs to instead")
    public static boolean transformTeleports = true;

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

    @Config.Comment("Scale of the mini ship creator")
    public static double miniShipSize = 0.5;

    @Config.Comment("Minimum scale of ships")
    public static double minScaling = 0.25;

    @Config.Comment("Set when the Mass Tooltip is Visible. ADVANCED is while F3+H is on")
    public static MassTooltip massTooltipVisibility = MassTooltip.ADVANCED;

    @Config.Comment("Use Imperial Units to show Mass")
    public static boolean useImperialUnits = false;

    @Config.Comment("Renders the VS2 debug HUD with TPS")
    public static boolean renderDebugText = false;

    @Config.Comment("Fix the colors of grass, leaves and water on ships, which otherwise come from the biome where the ship's blocks are kept. Shows once the blocks are drawn anew")
    public static boolean fixBlockTinting = false;

    @Config.Comment("Sounds change their pitch when they come closer or move away")
    public static boolean enableDopplerEffect = true;

    @Config.Comment("How strong that is. 1 is like in reality")
    public static double dopplerEffectScale = 1.0 / 20;

    @Config.Comment("The permission level that each /vs command needs, from 0 to 4")
    public static final Commands commands = new Commands();

    @Config.Comment("More about the physics. The defaults are VS2's, and rarely need a change")
    public static final Physics physics = new Physics();

    public static final class Physics {
        @Config.Comment("Sets number of sub-steps used by Krunch")
        public int physicsSubSteps = 20;
        @Config.Comment("Sets number of iterations per sub-steps used by Krunch Classic. Typically 1 is enough, increasing substeps is more substantial")
        public int krunchIterations = 1;
        @Config.Comment("The maximum number of iterations used by PhysX to resolve positions. Higher values are more accurate but heavier to compute")
        public int positionIterations = 8;
        @Config.Comment("The maximum number of iterations used by PhysX to resolve velocity. Higher values are more accurate but heavier to compute")
        public int velocityIterations = 2;
        @Config.Comment("Limit the max collision de-penetration speed so that rigid bodies don't go flying apart when they overlap")
        public double maxDePenetrationSpeed = 10;
        @Config.Comment("How fast the physics is running. 1.0 is full speed, 0.5 is 50% speed, etc.")
        public double physicsSpeed = 1;
        @Config.Comment("How long ships are held in place after loading so physics and joints can stabilize. Set to 0 to disable")
        public double shipLoadFreezeSeconds = 5;
        @Config.Comment("How many threads are used by Krunch physics. With 0, it needs no extra threads. With -1, 4 fewer than your processor has")
        public int physicsThreads = -1;
        @Config.Comment("Synchronize the physics thread and the game thread")
        public boolean synchronizePhysics = false;
        @Config.Comment("Default is 3, for 60 phys ticks per second")
        public int physicsTicksPerGameTick = 3;
        @Config.Comment("Number of terrain baking threads, more is good for preventing stutters when flying fast ships. However, too many will overload the cpu which will lag the game. With -1, 4 fewer than your processor has")
        public int terrainBakingThreads = -1;
        @Config.Comment("Thread priority of terrain baking threads. 5 is default priority, higher is higher priority, lower is lower priority")
        public int terrainBakingThreadPriority = 5;
        @Config.Comment("Number of terrain deletion threads. Typically just 1 is fine")
        public int terrainDeletionThreads = 1;
        @Config.Comment("Thread priority of terrain deletion threads. These are used to clean up memory, so they can be lower priority")
        public int terrainDeletionThreadPriority = 4;
    }

    public enum MassTooltip { ALWAYS, ADVANCED, DISABLED }

    public static final class Commands {
        public int deleteShipCommandPerms = 2;
        public int getShipCommandPerms = 0;
        @Config.Comment("For /vs get-air and /vs get-gravity")
        public int getAirValuesPerms = 0;
        public int renameShipCommandPerms = 2;
        public int remassShipCommandPerms = 2;
        public int scaleShipCommandPerms = 2;
        public int setStaticShipCommandPerms = 2;
        public int teleportShipCommandPerms = 2;
        public int changeBackendCommandPerms = 4;
        public int dryShipCommandPerms = 2;
    }

    @Config.Comment("More blocks that never become part of a ship, such as minecraft:obsidian. In VS2, this is the tag assemble_blacklist")
    public static String[] assembleBlacklist = {};

    @Config.Comment("Default mass for blocks that do not have it defined in data or code. Blocks with masses below 100 float in water")
    public static double defaultBlockMass = 1000;

    @Config.Comment("Default elasticity coefficient for blocks. Higher values make blocks more bouncy")
    public static double defaultBlockElasticity = 0.3;

    @Config.Comment("Default friction coefficient for blocks. Lower values make blocks more slippery")
    public static double defaultBlockFriction = 0.5;

    public static boolean isConnectivityEnabled(boolean client) { return enableConnectivity && (!client || enableClientConnectivity); }
}

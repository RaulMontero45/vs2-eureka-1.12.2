package io.github.raulmontero45.eurekaport;

import net.minecraftforge.common.config.Config;

/** Eureka's settings, with its names, defaults and descriptions. The game reads them from config/eurekaport.cfg when it starts. */
@Config(modid = "eurekaport")
public final class EurekaConfig {

    private EurekaConfig() { }

    @Config.Comment("Movement power per engine when heated fully")
    public static float enginePowerLinear = 500000F;

    @Config.Comment("Movement power per engine with minimal heat")
    public static float enginePowerLinearMin = 10000F;

    @Config.Comment("Turning power per engine when heated fully")
    public static float enginePowerAngular = 1.0F;

    @Config.Comment("Turning power per engine when minimal heat")
    public static float enginePowerAngularMin = 0.0F;

    @Config.Comment("The amount of heat a engine loses per tick")
    public static float engineHeatLoss = 0.01F;

    @Config.Comment("The amount of heat a gain per tick (when burning)")
    public static float engineHeatGain = 0.03F;

    @Config.Comment("Increases heat gained at low heat level, and increased heat decreases when at high heat and not consuming fuel")
    public static float engineHeatChangeExponent = 0.1F;

    @Config.Comment("Pause fuel consumption and power when block is powered")
    public static boolean engineRedstoneBehaviorPause = false;

    @Config.Comment("Number of Balloons a single engine can power. 0 disables the feature")
    public static int maxBalloonsPerEngine = 0;

    @Config.Comment("Avoids consuming fuel when heat is 100%")
    public static boolean engineFuelSaving = false;

    @Config.Comment("Increasing this value will result in more items being able to converted to fuel")
    public static int engineMinCapacity = 2000;

    @Config.Comment("Fuel burn time multiplier")
    public static float engineFuelMultiplier = 2F;

    @Config.Comment("Extra engine power for when having multiple engines per engine")
    public static double engineBoost = 0.2;

    @Config.Comment("At what amount of engines the boost will start taking effect")
    public static double engineBoostOffset = 2.5;

    @Config.Comment("The final linear boost will be raised to the power of 2, and the result of the delta is multiple by this value")
    public static double engineBoostExponentialPower = 0.000001;

    @Config.Comment("Max speed of a ship with engines (actual max speed varies with engines and mass.)")
    public static double maxSpeedFromEngines = 12.0;

    @Config.Comment("Max reverse speed of a ship with engines")
    public static double maxReverseSpeedFromEngines = 5.0;

    @Config.Comment("The speed at which the ship stabilizes")
    public static double stabilizationSpeed = 10.0;

    @Config.Comment("How how much force is Kg each floater supports")
    public static double floaterBuoyantLift = 2_000.0;

    @Config.Comment("The maximum amount extra each floater will multiply the buoyant force by, irrespective of mass")
    public static double maxFloaterBuoyantFactor = 0.1;

    @Config.Comment("how much the mass decreases the speed.")
    public static double speedMassScale = 1.0;

    @Config.Comment("Vertical sensitivity when ascending")
    public static double baseImpulseElevationRate = 2.0;

    @Config.Comment("Vertical sensitivity when descending")
    public static double baseImpulseDescendRate = 4.0;

    @Config.Comment("The max elevation speed boost gained by having extra extra balloons")
    public static double balloonElevationMaxSpeed = 5.5;

    @Config.Comment("Ascend and descend acceleration")
    public static double elevationSnappiness = 1.0;

    @Config.Comment("Allows ships without a helm (passive ships) to use floaters and balloons")
    public static boolean allowFloatersAndBalloonsOnNonEurekaShips = true;

    @Config.Comment("The height where balloons starts to loose effectiveness on ships without a helm")
    public static double passiveBalloonMinHeight = 64.0;

    @Config.Comment("The height where balloons effectiveness is zero on ships without a helm")
    public static double passiveBalloonMaxHeight = 400.0;

    @Config.Comment("Allow Eureka controlled ships to be affected by fluid drag")
    public static boolean doFluidDrag = false;

    @Config.Comment("Amount of mass in kg a balloon can lift")
    public static double massPerBalloon = 5000.0;

    @Config.Comment("The maximum linear velocity at any point on the ship caused by helm torque")
    public static double turnSpeed = 3.0;

    @Config.Comment("The maximum linear acceleration at any point on the ship caused by helm torque")
    public static double turnAcceleration = 10.0;

    @Config.Comment("The maximum distance from center of mass to one end of the ship considered by the turn speed. At it's default of 16, it ensures that really large ships will turn at the same speed as a ship with a center of mass only 16 blocks away from the farthest point in the ship. That way, large ships do not turn painfully slowly")
    public static double maxSizeForTurnSpeedPenalty = 16.0;

    @Config.Comment("How much torque a ship will apply to try and keep level")
    public static double stabilizationTorqueConstant = 15.0;

    @Config.Comment("How fast a ship will stop. 1 = fast stop, 0 = slow stop")
    public static double linearStabilizeMaxAntiVelocity = 1.0;

    @Config.Comment("Stronger stabilization with higher mass, less at higher speeds.")
    public static double scaledInstability = 70.0;

    @Config.Comment("Less stabilization at higher speed.")
    public static double unscaledInstability = 0.1;

    @Config.Comment("How fast a ship will stop and accelerate.")
    public static double linearMassScaling = 0.0002;

    @Config.Comment("Base mass for linear acceleration in Kg.")
    public static double linearBaseMass = 50.0;

    @Config.Comment("Max mass for the linear stabilisation, will smooth out before reaching max value.")
    public static double linearMaxMass = 10000.0;

    @Config.Comment("Max unscaled speed in m/s without engines.")
    public static double linearBaseSpeed = 3.0;

    @Config.Comment("How much inertia affects Eureka ships. Max 10 = full inertia")
    public static double antiVelocityMassRelevance = 0.8;

    @Config.Comment("Chance for popped balloons to pop adjacent balloons, per side")
    public static double popSideBalloonChance = 0.3;

    @Config.Comment("Whether the ship helm assembles diagonally connected blocks or not")
    public static boolean diagonals = true;

    @Config.Comment("Weight of ballast when lowest redstone power")
    public static double ballastWeight = 10000.0;

    @Config.Comment("Weight of ballast when highest redstone power")
    public static double ballastNoWeight = 1000.0;

    @Config.Comment("More blocks that the helm never makes part of a ship, such as minecraft:stone. In Eureka, this is the tag assemble_blacklist")
    public static String[] assembleBlacklist = {};

    @Config.Comment("Whether or not disassembly is permitted")
    public static boolean allowDisassembly = true;

    @Config.Comment("Maximum number of blocks allowed in a ship. Set to 0 for no limit")
    public static int maxShipBlocks = 32 * 32 * 32;

    @Config.Comment("Time until disassembling skips aligning and forces disassembling")
    public static int disassemblingTimeUntilForced = 1000;

    @Config.Comment("How much % of the blocks in ship need to touch water until non flying ships loose engine power.")
    public static double waterContactRequiredForNonFlyingShipEngine = 0.1;
}

package io.github.raulmontero45.eurekaport;

/**
 * What sets another mod's engine apart from Eureka's. Translated from Eureka's API (Apache-2.0).
 *
 * @param powerMultiplier how many standard engines worth of power this engine gives at the same heat
 * @param fuelMultiplier multiplier on burn time of fuel (higher is more fuel efficient)
 * @param heatGainMultiplier multiplier on how fast the engine heats up
 */
public record EngineStats(double powerMultiplier, float fuelMultiplier, float heatGainMultiplier) {
    public static final EngineStats DEFAULT = new EngineStats(1, 1, 1);
}

package com.ldtteam.multipiston;

import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Server config (config/multipiston-server.toml, can be overridden per world in the serverconfig folder).
 * Holds the limits. They are decided by the server and synced to the clients when they join.
 */
public final class ServerConfig
{
    /**
     * Hard limits, independent of the config (protect against absurd values).
     * Speed 11 already gives one step per game tick (20 / 11 = 1 tick), so higher values make no difference.
     */
    public static final int HARD_MAX_RANGE = 64;
    public static final int HARD_MAX_SPEED = 11;

    public static final ModConfigSpec SPEC;

    private static final ModConfigSpec.IntValue MAX_RANGE;
    private static final ModConfigSpec.IntValue MAX_SPEED;

    static
    {
        final ModConfigSpec.Builder builder = new ModConfigSpec.Builder();
        builder.push("limits");
        MAX_RANGE = builder.comment("Maximum distance in blocks, for both piston types.")
                      .defineInRange("maxRange", HARD_MAX_RANGE, 1, HARD_MAX_RANGE);
        MAX_SPEED = builder.comment("Maximum speed, for both piston types (11 = one block per game tick, the fastest possible).")
                      .defineInRange("maxSpeed", HARD_MAX_SPEED, 1, HARD_MAX_SPEED);
        builder.pop();
        SPEC = builder.build();
    }

    private ServerConfig() { /* prevent construction */ }

    /**
     * @return the maximum distance, or the hard limit while no world is loaded.
     */
    public static int maxRange()
    {
        return SPEC.isLoaded() ? MAX_RANGE.get() : HARD_MAX_RANGE;
    }

    /**
     * @return the maximum speed, or the hard limit while no world is loaded.
     */
    public static int maxSpeed()
    {
        return SPEC.isLoaded() ? MAX_SPEED.get() : HARD_MAX_SPEED;
    }
}

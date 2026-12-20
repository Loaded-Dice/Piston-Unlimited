package com.ldtteam.multipiston.client;

import com.ldtteam.multipiston.PistonPreset;
import com.ldtteam.multipiston.ServerConfig;
import com.ldtteam.multipiston.TileEntityMultiPiston;
import net.minecraft.core.Direction;
import net.neoforged.neoforge.common.ModConfigSpec;

/**
 * Client config (config/multipiston-client.toml): personal settings of the player.
 */
public final class ClientConfig
{
    public static final ModConfigSpec SPEC;

    private static final ModConfigSpec.BooleanValue PLAY_SOUNDS;

    private static final ModConfigSpec.EnumValue<Direction> MULTI_INPUT;
    private static final ModConfigSpec.EnumValue<Direction> MULTI_OUTPUT;
    private static final ModConfigSpec.IntValue             MULTI_RANGE;
    private static final ModConfigSpec.IntValue             MULTI_SPEED;

    private static final ModConfigSpec.EnumValue<Direction> STACK_OUTPUT;
    private static final ModConfigSpec.IntValue             STACK_SPEED;

    static
    {
        final ModConfigSpec.Builder builder = new ModConfigSpec.Builder();

        builder.push("general");
        PLAY_SOUNDS = builder.comment("Play the sounds of moving pistons.").define("playSounds", true);
        builder.pop();

        builder.comment("Last used settings per piston type. A newly placed piston of that type starts with these values.")
          .push("presets");

        builder.push("multipiston");
        MULTI_INPUT = builder.defineEnum("input", PistonPreset.DEFAULT.input());
        MULTI_OUTPUT = builder.defineEnum("output", PistonPreset.DEFAULT.output());
        MULTI_RANGE = builder.defineInRange("range", TileEntityMultiPiston.DEFAULT_RANGE, 1, ServerConfig.HARD_MAX_RANGE);
        MULTI_SPEED = builder.defineInRange("speed", TileEntityMultiPiston.DEFAULT_SPEED, 1, ServerConfig.HARD_MAX_SPEED);
        builder.pop();

        builder.push("stackpiston");
        STACK_OUTPUT = builder.defineEnum("output", PistonPreset.DEFAULT.output());
        STACK_SPEED = builder.defineInRange("speed", TileEntityMultiPiston.DEFAULT_SPEED, 1, ServerConfig.HARD_MAX_SPEED);
        builder.pop();

        builder.pop();
        SPEC = builder.build();
    }

    private ClientConfig() { /* prevent construction */ }

    public static boolean playSounds()
    {
        return !SPEC.isLoaded() || PLAY_SOUNDS.get();
    }

    public static PistonPreset multiPistonPreset()
    {
        return new PistonPreset(MULTI_INPUT.get(), MULTI_OUTPUT.get(), MULTI_RANGE.get(), MULTI_SPEED.get());
    }

    public static PistonPreset stackPistonPreset()
    {
        final Direction output = STACK_OUTPUT.get();
        return new PistonPreset(output.getOpposite(), output, TileEntityMultiPiston.DEFAULT_RANGE, STACK_SPEED.get());
    }

    /**
     * Remember the settings of a multi-piston. Saving fires the config reload event, which also updates the server.
     */
    public static void saveMultiPistonPreset(final PistonPreset preset)
    {
        MULTI_INPUT.set(preset.input());
        MULTI_OUTPUT.set(preset.output());
        MULTI_RANGE.set(preset.range());
        MULTI_SPEED.set(preset.speed());
        SPEC.save();
    }

    /**
     * Remember the settings of a stack piston. Saving fires the config reload event, which also updates the server.
     */
    public static void saveStackPistonPreset(final Direction output, final int speed)
    {
        STACK_OUTPUT.set(output);
        STACK_SPEED.set(speed);
        SPEC.save();
    }
}

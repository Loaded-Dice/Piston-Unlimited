package com.ldtteam.multipiston;

import net.minecraft.core.Direction;
import net.neoforged.neoforge.common.ModConfigSpec;

import java.util.function.Supplier;

/**
 * Common config of the mod (file: config/multipiston-common.toml).
 * Contains the limits, the sound switch and one preset slot per piston type.
 */
public final class Config {
    /**
     * Hard limits, independent of the config (protect against absurd values).
     * Speed 11 already gives one step per game tick (20 / 11 = 1 tick), so higher values make no difference.
     */
    public static final int HARD_MAX_RANGE = 64;
    public static final int HARD_MAX_SPEED = 11;

    /**
     * The config limits default to the absolute maximum (no separate in-game limit needed by default).
     */
    private static final int DEFAULT_MAX_RANGE = HARD_MAX_RANGE;
    private static final int DEFAULT_MAX_SPEED = HARD_MAX_SPEED;

    public static final ModConfigSpec SPEC;

    public static final ModConfigSpec.BooleanValue PLAY_SOUNDS;
    public static final ModConfigSpec.IntValue     MAX_RANGE;
    public static final ModConfigSpec.IntValue     MAX_SPEED;

    /**
     * One preset slot per piston type.
     */
    public static final Preset MULTI_PISTON;
    public static final Preset REFERENCE_PISTON;

    static {
        final ModConfigSpec.Builder b = new ModConfigSpec.Builder();

        b.push("general");
        PLAY_SOUNDS = b.comment("Play piston sounds while the pistons move or place blocks.")
                       .define("playSounds", true);
        MAX_RANGE = b.comment("Maximum range (length) that can be set in the piston GUI.")
                     .defineInRange("maxRange", DEFAULT_MAX_RANGE, 1, HARD_MAX_RANGE);
        MAX_SPEED = b.comment("Maximum speed that can be set in the piston GUI (11 = one step per game tick, the fastest possible).")
                     .defineInRange("maxSpeed", DEFAULT_MAX_SPEED, 1, HARD_MAX_SPEED);
        b.pop();

        b.comment("Last confirmed settings per piston type. A newly placed piston of that type starts with these values.",
                  "The defaults (range 3, speed 5) are the initial values of the very first piston.")
         .push("presets");
        MULTI_PISTON = new Preset(b, "multipiston");
        REFERENCE_PISTON = new Preset(b, "referencepiston");
        b.pop();

        SPEC = b.build();
    }

    private Config() { /* static only */ }

    public static boolean playSounds() { return safeGet(PLAY_SOUNDS::get, true); }

    public static int maxRange() { return safeGet(MAX_RANGE::get, DEFAULT_MAX_RANGE); }

    public static int maxSpeed() { return safeGet(MAX_SPEED::get, DEFAULT_MAX_SPEED); }

    /**
     * Select the preset slot matching the piston type.
     */
    public static Preset presetFor(final TileEntityMultiPiston te) {
        return (te instanceof TileEntityReferencePiston) ? REFERENCE_PISTON : MULTI_PISTON;
    }

    /**
     * Config values throw if read before the config is loaded: fall back to a default then.
     */
    private static <T> T safeGet(final Supplier<T> getter, final T fallback) {
        try { return getter.get(); }
        catch (final IllegalStateException e) { return fallback; }
    }

    /**
     * Preset slot: input, output, range and speed of one piston type.
     */
    public static final class Preset {
        private final ModConfigSpec.EnumValue<Direction> input;
        private final ModConfigSpec.EnumValue<Direction> output;
        private final ModConfigSpec.IntValue             range;
        private final ModConfigSpec.IntValue             speed;

        private Preset(final ModConfigSpec.Builder b, final String name) {
            b.push(name);
            input = b.defineEnum("input", Direction.UP);
            output = b.defineEnum("output", Direction.DOWN);
            range = b.defineInRange("range", TileEntityMultiPiston.DEFAULT_RANGE, 1, HARD_MAX_RANGE);
            speed = b.defineInRange("speed", TileEntityMultiPiston.DEFAULT_SPEED, 1, HARD_MAX_SPEED);
            b.pop();
        }

        /**
         * Apply this preset to a (newly placed) piston.
         */
        public void applyTo(final TileEntityMultiPiston te) {
            try {
                final Direction in = input.get();
                final Direction out = output.get();
                if (in == out) { return; }  // invalid preset (edited by hand): keep the defaults

                te.setInput(in);
                te.setOutput(out);
                te.setRange(range.get());
                te.setSpeed(speed.get());
            }
            catch (final IllegalStateException e) {
                // Config not loaded yet: keep the defaults
            }
        }

        /**
         * Store the settings of a piston in this preset slot and write the config file.
         */
        public void saveFrom(final TileEntityMultiPiston te) {
            try {
                input.set(te.getInput());
                output.set(te.getOutput());
                range.set(Math.min(te.getRange(), HARD_MAX_RANGE));
                speed.set(Math.min(te.getSpeed(), HARD_MAX_SPEED));
                SPEC.save();
            }
            catch (final IllegalStateException e) {
                // Config not loaded yet: nothing to save
            }
        }
    }
}

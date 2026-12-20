package com.ldtteam.multipiston;

import net.minecraft.core.Direction;
import net.minecraft.network.FriendlyByteBuf;

/**
 * Settings a newly placed piston starts with.
 * The stack piston only uses the output direction and the speed.
 */
public record PistonPreset(Direction input, Direction output, int range, int speed)
{
    public static final PistonPreset DEFAULT =
      new PistonPreset(Direction.UP, Direction.DOWN, TileEntityMultiPiston.DEFAULT_RANGE, TileEntityMultiPiston.DEFAULT_SPEED);

    public PistonPreset(final FriendlyByteBuf buf)
    {
        this(buf.readEnum(Direction.class), buf.readEnum(Direction.class), buf.readVarInt(), buf.readVarInt());
    }

    public void write(final FriendlyByteBuf buf)
    {
        buf.writeEnum(input);
        buf.writeEnum(output);
        buf.writeVarInt(range);
        buf.writeVarInt(speed);
    }
}

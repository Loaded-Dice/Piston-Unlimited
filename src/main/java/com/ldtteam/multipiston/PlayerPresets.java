package com.ldtteam.multipiston;

import net.minecraft.world.entity.player.Player;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;

import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Server side copy of the presets from the client config of each online player.
 * Keeping them on the server allows a new piston to start with the right settings immediately.
 */
public final class PlayerPresets
{
    private record Presets(PistonPreset multiPiston, PistonPreset stackPiston) {}

    private static final Presets DEFAULTS = new Presets(PistonPreset.DEFAULT, PistonPreset.DEFAULT);

    private static final Map<UUID, Presets> PRESETS = new ConcurrentHashMap<>();

    private PlayerPresets() { /* prevent construction */ }

    public static void set(final Player player, final PistonPreset multiPiston, final PistonPreset stackPiston)
    {
        PRESETS.put(player.getUUID(), new Presets(multiPiston, stackPiston));
    }

    public static PistonPreset get(final Player player, final TileEntityMultiPiston piston)
    {
        final Presets presets = PRESETS.getOrDefault(player.getUUID(), DEFAULTS);
        return piston instanceof TileEntityStackPiston ? presets.stackPiston() : presets.multiPiston();
    }

    public static void onLogout(final PlayerEvent.PlayerLoggedOutEvent event)
    {
        PRESETS.remove(event.getEntity().getUUID());
    }
}

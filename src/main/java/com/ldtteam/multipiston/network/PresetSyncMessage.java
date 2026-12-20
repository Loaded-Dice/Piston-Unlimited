package com.ldtteam.multipiston.network;

import com.ldtteam.common.network.AbstractServerPlayMessage;
import com.ldtteam.common.network.PlayMessageType;
import com.ldtteam.multipiston.PistonPreset;
import com.ldtteam.multipiston.PlayerPresets;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.neoforged.neoforge.network.handling.IPayloadContext;

import static com.ldtteam.multipiston.MultiPiston.MOD_ID;

/**
 * Tells the server which presets the client has stored for newly placed pistons.
 */
public class PresetSyncMessage extends AbstractServerPlayMessage
{
    public static final PlayMessageType<?> TYPE = PlayMessageType.forServer(MOD_ID, "preset_sync", PresetSyncMessage::new);

    private final PistonPreset multiPiston;
    private final PistonPreset stackPiston;

    public PresetSyncMessage(final RegistryFriendlyByteBuf buf, final PlayMessageType<?> type)
    {
        super(buf, type);
        this.multiPiston = new PistonPreset(buf);
        this.stackPiston = new PistonPreset(buf);
    }

    public PresetSyncMessage(final PistonPreset multiPiston, final PistonPreset stackPiston)
    {
        super(TYPE);
        this.multiPiston = multiPiston;
        this.stackPiston = stackPiston;
    }

    @Override
    public void toBytes(final RegistryFriendlyByteBuf buf)
    {
        multiPiston.write(buf);
        stackPiston.write(buf);
    }

    @Override
    protected void onExecute(final IPayloadContext context, final ServerPlayer player)
    {
        PlayerPresets.set(player, multiPiston, stackPiston);
    }
}

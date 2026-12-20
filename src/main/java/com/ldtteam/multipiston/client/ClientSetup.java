package com.ldtteam.multipiston.client;

import com.ldtteam.multipiston.ModMenus;
import com.ldtteam.multipiston.network.PresetSyncMessage;
import net.minecraft.client.Minecraft;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.fml.ModContainer;
import net.neoforged.fml.config.ModConfig;
import net.neoforged.fml.event.config.ModConfigEvent;
import net.neoforged.neoforge.client.event.ClientPlayerNetworkEvent;
import net.neoforged.neoforge.client.event.RegisterMenuScreensEvent;
import net.neoforged.neoforge.client.event.sound.PlaySoundEvent;

import static com.ldtteam.multipiston.MultiPiston.MOD_ID;

/**
 * Everything that only exists on the client. Must not be loaded on a dedicated server.
 */
public final class ClientSetup
{
    private ClientSetup() { /* prevent construction */ }

    public static void init(final ModContainer modContainer, final IEventBus modBus, final IEventBus gameBus)
    {
        modContainer.registerConfig(ModConfig.Type.CLIENT, ClientConfig.SPEC);

        modBus.addListener(ClientSetup::onRegisterScreens);
        modBus.addListener(ClientSetup::onConfigReload);
        gameBus.addListener(ClientSetup::onLogin);
        gameBus.addListener(ClientSetup::onPlaySound);
    }

    private static void onRegisterScreens(final RegisterMenuScreensEvent event)
    {
        event.register(ModMenus.STACK_PISTON.get(), StackPistonScreen::new);
    }

    private static void onLogin(final ClientPlayerNetworkEvent.LoggingIn event)
    {
        sendPresets();
    }

    /**
     * Fired when the config was saved by the mod or edited by hand, possibly on a file watcher thread.
     */
    private static void onConfigReload(final ModConfigEvent.Reloading event)
    {
        if (event.getConfig().getSpec() == ClientConfig.SPEC)
        {
            Minecraft.getInstance().execute(ClientSetup::sendPresets);
        }
    }

    private static void sendPresets()
    {
        if (Minecraft.getInstance().getConnection() != null)
        {
            new PresetSyncMessage(ClientConfig.multiPistonPreset(), ClientConfig.stackPistonPreset()).sendToServer();
        }
    }

    private static void onPlaySound(final PlaySoundEvent event)
    {
        if (event.getOriginalSound().getLocation().getNamespace().equals(MOD_ID) && !ClientConfig.playSounds())
        {
            event.setSound(null);
        }
    }
}

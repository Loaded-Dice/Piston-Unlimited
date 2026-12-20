package com.ldtteam.multipiston;

import net.minecraft.core.registries.Registries;
import net.minecraft.sounds.SoundEvent;
import net.neoforged.neoforge.registries.DeferredHolder;
import net.neoforged.neoforge.registries.DeferredRegister;

import static com.ldtteam.multipiston.MultiPiston.MOD_ID;

/**
 * Own sound events (they play the vanilla piston sounds), so every client can mute them without muting vanilla pistons.
 */
public final class ModSounds
{
    public static final DeferredRegister<SoundEvent> SOUNDS = DeferredRegister.create(Registries.SOUND_EVENT, MOD_ID);

    public static final DeferredHolder<SoundEvent, SoundEvent> PISTON_EXTEND  = SOUNDS.register("piston_extend", SoundEvent::createVariableRangeEvent);
    public static final DeferredHolder<SoundEvent, SoundEvent> PISTON_RETRACT = SOUNDS.register("piston_retract", SoundEvent::createVariableRangeEvent);

    private ModSounds() { /* prevent construction */ }
}

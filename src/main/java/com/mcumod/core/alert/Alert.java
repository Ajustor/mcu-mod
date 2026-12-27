package com.mcumod.core.alert;

import net.minecraft.core.registries.Registries;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.sounds.SoundEvent;

/**
 * Something everybody around should know at once: a banner across the top of the screen, with a sound.
 *
 * @param colour of the banner, without its opacity
 * @param ticks  how long it stays
 */
public record Alert(Component title, Component text, int colour, SoundEvent sound, int ticks) {

	public static final int HOSTILE = 0xE0503C, NEWS = 0x7FA6C9;

	public static final StreamCodec<RegistryFriendlyByteBuf, Alert> CODEC = StreamCodec.composite(
			ComponentSerialization.STREAM_CODEC, Alert::title,
			ComponentSerialization.STREAM_CODEC, Alert::text,
			ByteBufCodecs.INT, Alert::colour,
			ByteBufCodecs.registry(Registries.SOUND_EVENT), Alert::sound,
			ByteBufCodecs.VAR_INT, Alert::ticks,
			Alert::new);
}

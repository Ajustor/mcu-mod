package com.mcumod.phases.stark.jarvis;

import com.mcumod.phases.stark.StarkPower;
import java.util.Locale;
import java.util.Optional;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.Component;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/**
 * One of the things a sensor tells. The words for it are {@code measure.<namespace>.<path>}, with the value, the most it can be, how much that
 * is out of a hundred, and the text; those of a flag end in {@code .on} or {@code .off}.
 *
 * @param value 0 or 1 for a flag
 * @param most  0 if there is no such thing
 */
public record Measure(Identifier id, Form form, long value, long most, Optional<Component> text) {

	public enum Form {
		FLAG, AMOUNT, TEXT
	}

	public static final StreamCodec<RegistryFriendlyByteBuf, Measure> STREAM_CODEC = StreamCodec.composite(Identifier.STREAM_CODEC, Measure::id,
			ByteBufCodecs.VAR_INT.map(i -> Form.values()[Math.clamp(i, 0, Form.values().length - 1)], Form::ordinal), Measure::form,
			ByteBufCodecs.VAR_LONG, Measure::value, ByteBufCodecs.VAR_LONG, Measure::most, ComponentSerialization.OPTIONAL_STREAM_CODEC, Measure::text, Measure::new);

	public static Measure flag(Identifier id, boolean on) {
		return new Measure(id, Form.FLAG, on ? 1 : 0, 1, Optional.empty());
	}

	public static Measure amount(Identifier id, long value, long most) {
		return new Measure(id, Form.AMOUNT, value, most, Optional.empty());
	}

	public static Measure text(Identifier id, Component text) {
		return new Measure(id, Form.TEXT, 0, 0, Optional.of(text));
	}

	public boolean isOn() {
		return value != 0;
	}

	/** Out of a hundred. Only what is full says 100, and only what is empty 0. */
	public int percent() {
		return most <= 0 ? 0 : StarkPower.percent(value, most);
	}

	public Component words() {
		String key = id.toLanguageKey("measure");
		return form == Form.FLAG ? Component.translatable(key + (isOn() ? ".on" : ".off")) : Component.translatable(key, value, most, percent(), text.orElse(Component.empty()));
	}

	@Override
	public String toString() {
		return id + "=" + (form == Form.FLAG ? String.valueOf(isOn()) : form == Form.TEXT ? text.map(Component::getString).orElse("") : value + "/" + most).toLowerCase(Locale.ROOT);
	}
}

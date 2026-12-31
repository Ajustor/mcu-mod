package com.mcumod.phases.combo;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * A combo goes off: whoever is around draws it.
 *
 * @param first  who prepared it
 * @param second who set it off
 * @param others what {@link ComboEffect#go} gave
 * @param rgb    colour of the first hero
 */
public record ComboFired(String combo, int first, int second, List<Integer> others, int rgb) implements CustomPacketPayload {

	public static final Type<ComboFired> TYPE = new Type<>(McuMod.id("combo_fired"));
	public static final StreamCodec<ByteBuf, ComboFired> CODEC = StreamCodec.composite(ByteBufCodecs.STRING_UTF8, ComboFired::combo, ByteBufCodecs.VAR_INT, ComboFired::first,
			ByteBufCodecs.VAR_INT, ComboFired::second, ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()), ComboFired::others, ByteBufCodecs.INT, ComboFired::rgb, ComboFired::new);

	@Override
	public Type<ComboFired> type() {
		return TYPE;
	}
}

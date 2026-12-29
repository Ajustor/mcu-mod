package com.mcumod.assistant;

import com.mcumod.McuMod;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.chat.ComponentSerialization;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C: what came of an order. The player's own game puts it in the words of their assistant. */
public record ReplyPayload(List<Line.Said> said) implements CustomPacketPayload {

	/** Lines of one answer, at most. */
	public static final int LINES = 8;
	public static final StreamCodec<RegistryFriendlyByteBuf, Line.Said> SAID = StreamCodec.composite(
			ByteBufCodecs.idMapper(i -> Line.values()[Math.clamp(i, 0, Line.values().length - 1)], Line::ordinal), Line.Said::line,
			ComponentSerialization.TRUSTED_STREAM_CODEC.apply(ByteBufCodecs.list(8)), Line.Said::values,
			Line.Said::new);

	public static final Type<ReplyPayload> TYPE = new Type<>(McuMod.id("assistant_reply"));
	public static final StreamCodec<RegistryFriendlyByteBuf, ReplyPayload> CODEC = StreamCodec.composite(
			SAID.apply(ByteBufCodecs.list(LINES)), ReplyPayload::said, ReplyPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}

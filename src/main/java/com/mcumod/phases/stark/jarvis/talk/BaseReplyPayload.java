package com.mcumod.phases.stark.jarvis.talk;

import com.mcumod.McuMod;
import com.mcumod.assistant.Line;
import com.mcumod.assistant.ReplyPayload;
import com.mcumod.phases.stark.jarvis.JarvisRules;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * S2C: what a base says, to each of those close enough to hear it. Their own game puts it in the words of whoever is in the server.
 *
 * @param speaker   where the voice comes from
 * @param assistant one of {@link JarvisRules#ASSISTANTS}
 * @param yours     it answers that player; the others only hear it
 * @param ask       what the base wants to know from them
 * @param choices   the names it is about, for {@link Ask#WHICH}; ids for things to be made
 */
public record BaseReplyPayload(BlockPos speaker, String assistant, List<Line.Said> said, boolean yours, Ask ask, List<String> choices) implements CustomPacketPayload {

	public enum Ask {
		NOTHING, WHICH, LEVEL,
		/** Yes or no. */
		CONFIRM;

		private static final Ask[] ALL = values();
	}

	public static final Type<BaseReplyPayload> TYPE = new Type<>(McuMod.id("jarvis_base_reply"));
	public static final StreamCodec<RegistryFriendlyByteBuf, BaseReplyPayload> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, BaseReplyPayload::speaker,
			ByteBufCodecs.stringUtf8(16), BaseReplyPayload::assistant, ReplyPayload.SAID.apply(ByteBufCodecs.list(ReplyPayload.LINES)), BaseReplyPayload::said, ByteBufCodecs.BOOL, BaseReplyPayload::yours,
			ByteBufCodecs.VAR_INT.map(i -> Ask.ALL[Math.clamp(i, 0, Ask.ALL.length - 1)], Ask::ordinal), BaseReplyPayload::ask,
			ByteBufCodecs.stringUtf8(BaseOrderPayload.NAME).apply(ByteBufCodecs.list(JarvisRules.DEVICES)), BaseReplyPayload::choices, BaseReplyPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}

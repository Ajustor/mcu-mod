package com.mcumod.phases.stark.jarvis.talk;

import com.mcumod.McuMod;
import com.mcumod.assistant.BaseRequest;
import com.mcumod.assistant.BaseRequest.Kind;
import com.mcumod.phases.stark.jarvis.JarvisRules;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S: what a player asks the base that hears them. Only what was made of it: the sentence stays with their game, and so does the name of what is not there. */
public record BaseOrderPayload(BaseRequest request) implements CustomPacketPayload {

	public static final Type<BaseOrderPayload> TYPE = new Type<>(McuMod.id("jarvis_base_order"));
	/** Of a device, or the id of a thing. */
	static final int NAME = 128;
	private static final Kind[] KINDS = Kind.values();
	private static final StreamCodec<ByteBuf, BaseRequest> REQUEST = StreamCodec.composite(ByteBufCodecs.VAR_INT.map(i -> KINDS[Math.clamp(i, 0, KINDS.length - 1)], Kind::ordinal), BaseRequest::kind,
			ByteBufCodecs.stringUtf8(NAME).apply(ByteBufCodecs.list(JarvisRules.DEVICES)), BaseRequest::names, ByteBufCodecs.BOOL, BaseRequest::all,
			ByteBufCodecs.VAR_INT, BaseRequest::level, ByteBufCodecs.stringUtf8(16), BaseRequest::about, BaseRequest::new);
	public static final StreamCodec<ByteBuf, BaseOrderPayload> CODEC = REQUEST.map(BaseOrderPayload::new, BaseOrderPayload::request);

	public BaseOrderPayload {
		if (request.kind() == Kind.NOWHERE) request = new BaseRequest(Kind.NOWHERE, request.names(), request.all(), request.level(), "");
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}

package com.mcumod.core.network;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** S2C: a newcomer, let them choose what they begin as. @param open the hero paths this server lets them begin with */
public record OpenStartPayload(List<String> open) implements CustomPacketPayload {

	/** Not "open_start", which said nothing of what is open. */
	public static final Type<OpenStartPayload> TYPE = new Type<>(McuMod.id("open_start_choices"));
	public static final StreamCodec<ByteBuf, OpenStartPayload> CODEC = ByteBufCodecs.stringUtf8(64).apply(ByteBufCodecs.list(256)).map(OpenStartPayload::new, OpenStartPayload::open);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}

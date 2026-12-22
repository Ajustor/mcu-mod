package com.mcumod.core.network;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.ActionSlot;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S: "I let go of action slot X" (ends held abilities). */
public record ReleaseSlotPayload(ActionSlot slot) implements CustomPacketPayload {

	public static final Type<ReleaseSlotPayload> TYPE = new Type<>(McuMod.id("release_slot"));
	public static final StreamCodec<ByteBuf, ReleaseSlotPayload> CODEC =
			ByteBufCodecs.VAR_INT.map(i -> new ReleaseSlotPayload(ActionSlot.byOrdinal(i)), p -> p.slot().ordinal());

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}

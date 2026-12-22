package com.mcumod.core.network;

import com.mcumod.McuMod;
import com.mcumod.core.abilities.ActionSlot;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S: "I pressed action slot X". Carries intent only — the server decides everything. */
public record ActivateSlotPayload(ActionSlot slot) implements CustomPacketPayload {

	public static final Type<ActivateSlotPayload> TYPE = new Type<>(McuMod.id("activate_slot"));
	public static final StreamCodec<ByteBuf, ActivateSlotPayload> CODEC =
			ByteBufCodecs.VAR_INT.map(i -> new ActivateSlotPayload(ActionSlot.byOrdinal(i)), p -> p.slot().ordinal());

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}

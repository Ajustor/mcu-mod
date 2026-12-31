package com.mcumod.phases.contract;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** C2S: what a player decides. The server makes sure of everything. @param contract which one they mean: it may be another by now */
public record ContractPayload(Choice choice, String contract) implements CustomPacketPayload {

	/** The numbers travel. */
	public enum Choice {
		ACCEPT,
		/** Of an invitation, of one's own or to stop the others. */
		JOIN, DECLINE,
		/** The one they are on. */
		ABANDON,
		/** What they carry for it. */
		DROP
	}

	public static final Type<ContractPayload> TYPE = new Type<>(McuMod.id("contract"));
	public static final StreamCodec<ByteBuf, ContractPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT.map(i -> Choice.values()[Math.clamp(i, 0, Choice.values().length - 1)], Choice::ordinal), ContractPayload::choice,
			ByteBufCodecs.stringUtf8(256), ContractPayload::contract, ContractPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}

package com.mcumod.core.network;

import com.mcumod.McuMod;
import java.util.List;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/** Server → client: which of the players around are only seen from the Mirror Dimension. */
public record GhostsPayload(List<Integer> ids) implements CustomPacketPayload {

	public static final Type<GhostsPayload> TYPE = new Type<>(McuMod.id("ghosts"));
	public static final StreamCodec<RegistryFriendlyByteBuf, GhostsPayload> CODEC =
			ByteBufCodecs.VAR_INT.apply(ByteBufCodecs.list()).<RegistryFriendlyByteBuf>cast().map(GhostsPayload::new, GhostsPayload::ids);

	@Override
	public Type<GhostsPayload> type() {
		return TYPE;
	}
}

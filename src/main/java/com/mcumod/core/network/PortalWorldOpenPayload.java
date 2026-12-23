package com.mcumod.core.network;

import com.mcumod.McuMod;
import net.minecraft.core.BlockPos;
import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.network.protocol.game.CommonPlayerSpawnInfo;

/** S2C: the player starts seeing another dimension through a portal, around {@code center}. */
public record PortalWorldOpenPayload(CommonPlayerSpawnInfo world, BlockPos center) implements CustomPacketPayload {

	public static final Type<PortalWorldOpenPayload> TYPE = new Type<>(McuMod.id("portal_world_open"));
	public static final StreamCodec<RegistryFriendlyByteBuf, PortalWorldOpenPayload> CODEC = StreamCodec.composite(
			CommonPlayerSpawnInfo.STREAM_CODEC, PortalWorldOpenPayload::world,
			BlockPos.STREAM_CODEC, PortalWorldOpenPayload::center,
			PortalWorldOpenPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}

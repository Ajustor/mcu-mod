package com.mcumod.phases.phase3.space;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * S2C: the ship one is in goes to another world right after this.
 *
 * @param ship  its entity id, the same on the other side
 * @param seat  where the player sits
 * @param shift from here to there, as far as the server knows
 */
public record ShipCrossingPayload(int ship, int seat, Vec3 shift) implements CustomPacketPayload {

	public static final Type<ShipCrossingPayload> TYPE = new Type<>(McuMod.id("ship_crossing"));
	public static final StreamCodec<ByteBuf, ShipCrossingPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, ShipCrossingPayload::ship,
			ByteBufCodecs.VAR_INT, ShipCrossingPayload::seat,
			Vec3.STREAM_CODEC, ShipCrossingPayload::shift,
			ShipCrossingPayload::new);

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}

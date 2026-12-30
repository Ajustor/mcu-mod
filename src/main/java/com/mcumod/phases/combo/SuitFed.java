package com.mcumod.phases.combo;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.world.phys.Vec3;

/**
 * The suit of the Black Panther keeps the blow of a friend: light runs over it from there.
 *
 * @param at   where it was struck, from his feet
 * @param beam whether it was a repulsor, which goes no further
 */
public record SuitFed(int panther, int by, Vec3 at, boolean beam) implements CustomPacketPayload {

	public static final Type<SuitFed> TYPE = new Type<>(McuMod.id("suit_fed"));
	public static final StreamCodec<ByteBuf, SuitFed> CODEC = StreamCodec.composite(ByteBufCodecs.VAR_INT, SuitFed::panther, ByteBufCodecs.VAR_INT, SuitFed::by,
			Vec3.STREAM_CODEC, SuitFed::at, ByteBufCodecs.BOOL, SuitFed::beam, SuitFed::new);

	@Override
	public Type<SuitFed> type() {
		return TYPE;
	}
}

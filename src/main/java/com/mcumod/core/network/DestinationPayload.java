package com.mcumod.core.network;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.Identifier;

/**
 * C2S: a request from the destinations screen. The server checks everything again.
 *
 * @param action {@link #SAVE} (name: here), {@link #CHOOSE} / {@link #REMOVE} (index), {@link #AIM} (pos, dimension),
 *               {@link #REALM} (its id as {@code dimension})
 */
public record DestinationPayload(int action, int index, String name, BlockPos pos, Identifier dimension) implements CustomPacketPayload {

	public static final int SAVE = 0;
	public static final int CHOOSE = 1;
	public static final int REMOVE = 2;
	public static final int AIM = 3;
	public static final int REALM = 4;
	private static final Identifier NOWHERE = McuMod.id("none");

	public static final Type<DestinationPayload> TYPE = new Type<>(McuMod.id("destination"));
	public static final StreamCodec<ByteBuf, DestinationPayload> CODEC = StreamCodec.composite(
			ByteBufCodecs.VAR_INT, DestinationPayload::action,
			ByteBufCodecs.VAR_INT, DestinationPayload::index,
			ByteBufCodecs.stringUtf8(64), DestinationPayload::name,
			BlockPos.STREAM_CODEC, DestinationPayload::pos,
			Identifier.STREAM_CODEC, DestinationPayload::dimension,
			DestinationPayload::new);

	public static DestinationPayload save(String name) {
		return new DestinationPayload(SAVE, 0, name, BlockPos.ZERO, NOWHERE);
	}

	public static DestinationPayload onPlace(int action, int index) {
		return new DestinationPayload(action, index, "", BlockPos.ZERO, NOWHERE);
	}

	public static DestinationPayload aim(BlockPos pos, Identifier dimension) {
		return new DestinationPayload(AIM, 0, "", pos, dimension);
	}

	public static DestinationPayload realm(Identifier realm) {
		return new DestinationPayload(REALM, 0, "", BlockPos.ZERO, realm);
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}
}

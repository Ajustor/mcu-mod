package com.mcumod.phases.multiverse;

import com.mcumod.McuMod;
import io.netty.buffer.ByteBuf;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;

/**
 * S2C: what a breacher says on its screen.
 *
 * @param shows   somebody touched it: open the screen, else only bring it up to date
 * @param known   one bit for each universe that was ever opened
 * @param state   ordinal of {@link State}
 */
public record BreacherPayload(BlockPos pos, boolean shows, int here, int aim, int known, long stored, int state) implements CustomPacketPayload {

	public enum State {
		READY, WEAK, ROOM, ELSEWHERE, SPINS, OPEN;

		public boolean runs() {
			return this == SPINS || this == OPEN;
		}
	}

	public static final Type<BreacherPayload> TYPE = new Type<>(McuMod.id("breacher"));
	public static final StreamCodec<ByteBuf, BreacherPayload> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, BreacherPayload::pos, ByteBufCodecs.BOOL, BreacherPayload::shows,
			ByteBufCodecs.VAR_INT, BreacherPayload::here, ByteBufCodecs.VAR_INT, BreacherPayload::aim, ByteBufCodecs.VAR_INT, BreacherPayload::known,
			ByteBufCodecs.VAR_LONG, BreacherPayload::stored, ByteBufCodecs.VAR_INT, BreacherPayload::state, BreacherPayload::new);

	public State says() {
		return State.values()[Math.clamp(state, 0, State.values().length - 1)];
	}

	@Override
	public Type<? extends CustomPacketPayload> type() {
		return TYPE;
	}

	/** C2S: what is asked of it. @param wish the universe to lead to, or {@link #LOOK}, or {@link #SWITCH} */
	public record Wish(BlockPos pos, int wish) implements CustomPacketPayload {

		/** Only how it is now; open it, or close it. */
		public static final int LOOK = -1, SWITCH = -2;
		public static final Type<Wish> TYPE = new Type<>(McuMod.id("breacher_wish"));
		public static final StreamCodec<ByteBuf, Wish> CODEC = StreamCodec.composite(BlockPos.STREAM_CODEC, Wish::pos, ByteBufCodecs.VAR_INT, Wish::wish, Wish::new);

		@Override
		public Type<? extends CustomPacketPayload> type() {
			return TYPE;
		}
	}
}

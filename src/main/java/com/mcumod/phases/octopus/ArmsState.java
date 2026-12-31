package com.mcumod.phases.octopus;

import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * The arms somebody has on, for everybody who looks. Only sent when it changes: what the arms do in between, each client works out on its own.
 *
 * @param stow   out, or in the harness: each client moves them there on its own
 * @param length how long they may get, in pixels: each is only as long as it takes to hold what it holds
 */
public record ArmsState(boolean powered, ArmsStow stow, float length, List<ArmOrder> arms) {

	public static final StreamCodec<ByteBuf, ArmsState> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.BOOL, ArmsState::powered,
			ByteBufCodecs.idMapper(i -> ArmsStow.values()[Math.clamp(i, 0, ArmsStow.values().length - 1)], ArmsStow::ordinal), ArmsState::stow,
			ByteBufCodecs.FLOAT, ArmsState::length,
			ArmOrder.STREAM_CODEC.apply(ByteBufCodecs.list(ArmChain.ARMS)), ArmsState::arms,
			ArmsState::new);

	/** In the order of {@link ArmChain}. */
	public ArmOrder arm(int i) {
		return i < arms.size() ? arms.get(i) : ArmOrder.of(ArmMode.REST);
	}
}

package com.mcumod.phases.dormammu;

import io.netty.buffer.ByteBuf;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What everybody in the Dark Dimension sees of him and of the loop. Both sides work out the rest from {@link LoopRules}.
 *
 * @param since game time at which the phase began
 */
public record LoopView(LoopRules.Phase phase, long since, long seed, int loops, int weary, int touched) {

	public static final StreamCodec<ByteBuf, LoopView> STREAM_CODEC = StreamCodec.composite(
			ByteBufCodecs.idMapper(i -> LoopRules.Phase.values()[Math.clamp(i, 0, LoopRules.Phase.values().length - 1)], LoopRules.Phase::ordinal), LoopView::phase,
			ByteBufCodecs.VAR_LONG, LoopView::since,
			ByteBufCodecs.LONG, LoopView::seed,
			ByteBufCodecs.VAR_INT, LoopView::loops,
			ByteBufCodecs.VAR_INT, LoopView::weary,
			ByteBufCodecs.VAR_INT, LoopView::touched,
			LoopView::new);

	/** Ticks into the phase. */
	public double clock(double now) {
		return now - since;
	}

	public boolean isTouched(int node) {
		return (touched >> node & 1) != 0;
	}
}

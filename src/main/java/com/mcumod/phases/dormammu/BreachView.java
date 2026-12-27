package com.mcumod.phases.dormammu;

import com.mcumod.phases.dormammu.BreachRules.Stage;
import io.netty.buffer.ByteBuf;
import java.util.List;
import net.minecraft.core.BlockPos;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;

/**
 * What everybody sees of a breach, on its level: the stain above it, and the veins that run from its anchors. All of it is drawn,
 * nothing of the world changes.
 *
 * @param since   game time at which the stage began
 * @param anchors those that are still open; all three until they show
 */
public record BreachView(BlockPos at, Stage stage, long since, List<BlockPos> anchors) {

	public static final StreamCodec<ByteBuf, BreachView> STREAM_CODEC = StreamCodec.composite(
			BlockPos.STREAM_CODEC, BreachView::at,
			ByteBufCodecs.idMapper(i -> Stage.values()[Math.clamp(i, 0, Stage.values().length - 1)], Stage::ordinal), BreachView::stage,
			ByteBufCodecs.VAR_LONG, BreachView::since,
			BlockPos.STREAM_CODEC.apply(ByteBufCodecs.list(16)), BreachView::anchors,
			BreachView::new);

	public float stain(double now) {
		return BreachRules.stain(stage, now - since);
	}

	public float spread(double now) {
		return BreachRules.spread(stage, now - since);
	}
}

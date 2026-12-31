package com.mcumod.phases.story;

import com.mcumod.phases.side.Side;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;

/**
 * A chapter of the story: {@code data/<namespace>/mcu/act/<name>.json}. Data packs may add their own.
 *
 * @param side whose players it is told to. {@link Side#FREE}, that is nothing in the file: everybody but those of HYDRA
 * @param hero  the path whose own story it is; empty when it is for everybody of that side
 */
public record Act(int order, List<Mission> missions, Side side, String hero) {

	private static final Codec<Side> SIDE = Codec.STRING.comapFlatMap(name -> Side.of(name) == Side.FREE ? DataResult.error(() -> "No side is called " + name) : DataResult.success(Side.of(name)), Side::id);

	public static final Codec<Act> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.fieldOf("order").forGetter(Act::order),
			Mission.CODEC.listOf().fieldOf("missions").forGetter(Act::missions),
			Codec.STRING.optionalFieldOf("hero", "").forGetter(Act::hero),
			SIDE.optionalFieldOf("side").forGetter(act -> act.side == Side.FREE ? java.util.Optional.empty() : java.util.Optional.of(act.side))
	).apply(i, (order, missions, hero, side) -> new Act(order, missions, side.orElse(Side.FREE), hero)));

	public Act(int order, List<Mission> missions) {
		this(order, missions, Side.FREE);
	}

	public Act(int order, List<Mission> missions, Side side) {
		this(order, missions, side, "");
	}

	/** Whether somebody of that side is told an act of this one. */
	static boolean isFor(Side act, Side player) {
		return act == Side.FREE ? player != Side.HYDRA : act == player;
	}
}

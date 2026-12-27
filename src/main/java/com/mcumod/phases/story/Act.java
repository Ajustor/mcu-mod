package com.mcumod.phases.story;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;

/** A chapter of the story: {@code data/<namespace>/mcu/act/<name>.json}. Data packs may add their own. */
public record Act(int order, List<Mission> missions) {

	public static final Codec<Act> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.fieldOf("order").forGetter(Act::order),
			Mission.CODEC.listOf().fieldOf("missions").forGetter(Act::missions)
	).apply(i, Act::new));
}

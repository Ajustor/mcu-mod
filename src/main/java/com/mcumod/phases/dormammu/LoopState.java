package com.mcumod.phases.dormammu;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Locale;

/**
 * The fight as it is saved with the Dark Dimension. Nobody's name is in it: whoever is there is part of it.
 *
 * @param clock   ticks into the phase
 * @param seed    what he does, see {@link LoopRules#script}
 * @param loops   how many are behind him
 * @param touched which of the nodes of this loop, a bit each
 * @param empty   ticks since anybody was there
 */
public record LoopState(LoopRules.Phase phase, int clock, long seed, int loops, int weary, int touched, int empty) {

	private static final Codec<LoopRules.Phase> PHASE = Codec.STRING.xmap(LoopRules.Phase::of, p -> p.name().toLowerCase(Locale.ROOT));

	public static final Codec<LoopState> CODEC = RecordCodecBuilder.create(i -> i.group(
			PHASE.fieldOf("phase").forGetter(LoopState::phase),
			Codec.INT.fieldOf("clock").forGetter(LoopState::clock),
			Codec.LONG.fieldOf("seed").forGetter(LoopState::seed),
			Codec.INT.fieldOf("loops").forGetter(LoopState::loops),
			Codec.INT.fieldOf("weary").forGetter(LoopState::weary),
			Codec.INT.fieldOf("touched").forGetter(LoopState::touched),
			Codec.INT.fieldOf("empty").forGetter(LoopState::empty)).apply(i, LoopState::new));
}

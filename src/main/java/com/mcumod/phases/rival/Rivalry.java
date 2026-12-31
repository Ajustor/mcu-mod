package com.mcumod.phases.rival;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Map;

/**
 * What one rival and one player have behind them.
 *
 * @param meeting  the next one, see {@link RivalRules}
 * @param revenges he has had
 * @param next     no revenge before then, by the clock of the overworld
 * @param marks    what he got used to
 */
public record Rivalry(int meeting, int revenges, long next, Map<String, Float> marks) {

	public static final Rivalry NEW = new Rivalry(RivalRules.FIRST, 0, 0, Map.of());

	public static final Codec<Rivalry> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.INT.optionalFieldOf("meeting", 0).forGetter(Rivalry::meeting),
			Codec.INT.optionalFieldOf("revenges", 0).forGetter(Rivalry::revenges),
			Codec.LONG.optionalFieldOf("next", 0L).forGetter(Rivalry::next),
			Codec.unboundedMap(Codec.STRING, Codec.FLOAT).optionalFieldOf("marks", Map.of()).forGetter(Rivalry::marks)
	).apply(i, Rivalry::new));

	public Rivalry {
		marks = Map.copyOf(marks);
	}

	Rivalry at(int meeting) {
		return new Rivalry(meeting, revenges, next, marks);
	}

	/** He got away. */
	Rivalry fled(Map<String, Float> taken) {
		return new Rivalry(Math.min(RivalRules.DUEL, meeting + 1), revenges, next, RivalRules.learn(marks, taken));
	}

	Rivalry beaten(Map<String, Float> taken, long now) {
		return new Rivalry(RivalRules.REVENGE, meeting >= RivalRules.REVENGE ? revenges + 1 : revenges, now + RivalRules.PEACE, RivalRules.learn(marks, taken));
	}

	boolean isDueForRevenge(long now) {
		return meeting >= RivalRules.REVENGE && RivalRules.isDueForRevenge(revenges, next, now);
	}
}

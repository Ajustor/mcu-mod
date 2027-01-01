package com.mcumod.phases.symbiote;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/**
 * Who shares somebody's body, kept with them.
 *
 * @param food   how full it is, see {@link SymbioteRules}
 * @param greedy meals too many in a row
 */
public record SymbioteBond(float food, int greedy) {

	public static final Codec<SymbioteBond> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.FLOAT.optionalFieldOf("food", SymbioteRules.AT_FIRST).forGetter(SymbioteBond::food),
			Codec.INT.optionalFieldOf("greedy", 0).forGetter(SymbioteBond::greedy)).apply(i, SymbioteBond::new));

	static SymbioteBond fresh() {
		return new SymbioteBond(SymbioteRules.AT_FIRST, 0);
	}

	SymbioteBond with(float food) {
		return new SymbioteBond(food, greedy);
	}
}

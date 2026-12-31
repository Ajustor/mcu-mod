package com.mcumod.phases.contract;

import com.mcumod.phases.side.Side;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * What a player keeps of the contracts: the offers themselves are found again every time.
 *
 * @param met   those who give work, once spoken to
 * @param day   of the last one taken
 * @param taken all those taken that day, whatever became of them
 */
public record ContractLog(Set<String> met, long day, Set<String> taken) {

	public static final ContractLog NEW = new ContractLog(Set.of(), 0, Set.of());

	private static final Codec<Set<String>> NAMES = Codec.STRING.listOf().xmap(Set::copyOf, List::copyOf);
	public static final Codec<ContractLog> CODEC = RecordCodecBuilder.create(i -> i.group(
			NAMES.optionalFieldOf("met", Set.of()).forGetter(ContractLog::met),
			Codec.LONG.optionalFieldOf("day", 0L).forGetter(ContractLog::day),
			NAMES.optionalFieldOf("taken", Set.of()).forGetter(ContractLog::taken)).apply(i, ContractLog::new));

	public ContractLog {
		met = Set.copyOf(met);
		taken = Set.copyOf(taken);
	}

	public ContractLog meet(String giver) {
		return met.contains(giver) ? this : new ContractLog(with(met, giver), day, taken);
	}

	/** Whether somebody who gives work for that side knows them. */
	public boolean hasMet(Side side) {
		return met.stream().anyMatch(giver -> ContractRules.side(giver) == side);
	}

	public ContractLog take(String contract, long today) {
		return new ContractLog(met, today, today == day ? with(taken, contract) : Set.of(contract));
	}

	public boolean isTaken(String contract, long today) {
		return today == day && taken.contains(contract);
	}

	private static Set<String> with(Set<String> some, String one) {
		Set<String> all = new HashSet<>(some);
		all.add(one);
		return all;
	}
}

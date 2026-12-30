package com.mcumod.phases.contract;

import java.util.List;
import java.util.function.Function;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.ai.attributes.Attributes;

/** Those a contract says are met: how many of each party there must be, how many came. One at a time, for the server's sake and so that nobody sees a crowd appear. */
final class Muster {

	/** Ticks between two who come. */
	private static final int PACE = 5;

	private final Job job;
	private final int[] sent;
	/** Up against how many: those who join before anybody is there make it more, those who leave never less. */
	private int players;

	Muster(Job job) {
		this.job = job;
		sent = new int[job.contract().met().size()];
	}

	/** Whether somebody comes from the start, or in that wave. */
	static boolean isPossible(Contract contract, int wave) {
		return contract.met().stream().anyMatch(party -> party.wave() == wave && party.count() > 0 && TargetErrand.who(party) != null);
	}

	private int wanted(int party) {
		Contract.Party one = job.contract().met().get(party);
		return TargetErrand.who(one) == null ? 0 : ContractRules.count(one.count(), one.each(), players);
	}

	/** Every tick. */
	void tick() {
		if (!job.isThere()) players = Math.max(players, job.players());
	}

	/** @return whether all of that wave came */
	boolean isComplete(int wave) {
		List<Contract.Party> met = job.contract().met();
		for (int i = 0; i < sent.length; i++) if (met.get(i).wave() == wave && sent[i] < wanted(i)) return false;
		return true;
	}

	/** The next one of a wave, every few ticks. @param how puts one of that kind somewhere, or gives null when that cannot be now @return whoever came */
	Mob send(int wave, Function<EntityType<?>, Mob> how) {
		if (job.level().getGameTime() % PACE != 0) return null;
		List<Contract.Party> met = job.contract().met();
		for (int i = 0; i < sent.length; i++) {
			Contract.Party party = met.get(i);
			if (party.wave() != wave || sent[i] >= wanted(i)) continue;
			// Counted first: the job is saved as they come.
			sent[i]++;
			Mob one = how.apply(TargetErrand.who(party));
			if (one == null) sent[i]--;
			else if (party.health() != 1 && one.getAttribute(Attributes.MAX_HEALTH) != null) {
				one.getAttribute(Attributes.MAX_HEALTH).setBaseValue(one.getMaxHealth() * party.health());
				one.setHealth(one.getMaxHealth());
			}
			return one;
		}
		return null;
	}

	void save(CompoundTag saved) {
		saved.putIntArray("sent", sent);
		saved.putInt("players", players);
	}

	void load(CompoundTag saved) {
		int[] before = saved.getIntArray("sent").orElse(new int[0]);
		System.arraycopy(before, 0, sent, 0, Math.min(before.length, sent.length));
		players = saved.getIntOr("players", 0);
	}
}

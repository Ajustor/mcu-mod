package com.mcumod.phases.contract;

import java.util.Arrays;
import java.util.List;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.resources.Identifier;
import net.minecraft.world.entity.EntityType;

/** Somebody and their escort, all of whom must fall. Those they call to their help do not have to. */
final class TargetErrand extends Errand {

	static final Type TYPE = new Type() {
		@Override
		public Errand make(Job job) {
			return new TargetErrand(job);
		}

		@Override
		public boolean isPossible(Contract contract) {
			return contract.met().stream().anyMatch(party -> party.count() > 0 && who(party) != null);
		}
	};

	/** Ticks between two who come. */
	private static final int PACE = 5;

	/** How many of each party came. */
	private final int[] sent;
	/** Up against how many players: those who join before anybody is there make it more, those who leave never less. */
	private int players;

	private TargetErrand(Job job) {
		super(job);
		sent = new int[job.contract().met().size()];
	}

	private static EntityType<?> who(Contract.Party party) {
		Identifier id = Identifier.tryParse(party.who());
		return id == null ? null : BuiltInRegistries.ENTITY_TYPE.getOptional(id).orElse(null);
	}

	private int wanted(int party) {
		Contract.Party one = job.contract().met().get(party);
		return who(one) == null ? 0 : ContractRules.count(one.count(), one.each(), players);
	}

	@Override
	public void tick() {
		if (!job.isThere()) players = Math.max(players, job.players());
		if (job.level().getGameTime() % PACE != 0) return;
		List<Contract.Party> met = job.contract().met();
		for (int i = 0; i < sent.length; i++) {
			if (sent[i] >= wanted(i)) continue;
			// Counted first: the job is saved as they come.
			sent[i]++;
			if (job.send(who(met.get(i)), true) == null) sent[i]--;
			return;
		}
	}

	@Override
	public int total() {
		int all = 0;
		for (int i = 0; i < sent.length; i++) all += wanted(i);
		return all;
	}

	@Override
	public boolean finished() {
		return Arrays.stream(sent).sum() >= total() && job.roster().left() == 0;
	}

	@Override
	public CompoundTag save() {
		CompoundTag saved = new CompoundTag();
		saved.putIntArray("sent", sent);
		saved.putInt("players", players);
		return saved;
	}

	@Override
	public void load(CompoundTag saved) {
		int[] before = saved.getIntArray("sent").orElse(new int[0]);
		System.arraycopy(before, 0, sent, 0, Math.min(before.length, sent.length));
		players = saved.getIntOr("players", 0);
	}
}

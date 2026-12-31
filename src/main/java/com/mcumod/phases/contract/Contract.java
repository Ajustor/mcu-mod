package com.mcumod.phases.contract;

import com.mcumod.phases.side.Side;
import com.mcumod.phases.story.Mission;
import com.mojang.serialization.Codec;
import com.mojang.serialization.DataResult;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;
import java.util.Locale;

/**
 * Work that comes back: {@code data/<namespace>/mcu/contract/<name>.json}. Data packs may add their own. Its title is
 * {@code contract.<namespace>.<name>}, and {@code .brief} after that what is said of it.
 *
 * @param giver      who gives it: that is their side too
 * @param rank       0 simple, 1 hard, 2 priority
 * @param where      {@link #WILD}, or a structure
 * @param met        who is met there, in the order they come
 * @param experience as for a mission: see {@link Mission}
 */
public record Contract(Side side, String giver, Kind kind, int rank, String where, List<Party> met, int experience, List<Mission.Reward> rewards) {

	/** Anywhere, far from everything. */
	public static final String WILD = "wild";

	/** What there is to do. How it goes is for an {@link Errand} to say. */
	public enum Kind {
		TARGET, RETRIEVE, SABOTAGE, EXTRACTION, DEFENCE;

		static final Codec<Kind> CODEC = Codec.STRING.comapFlatMap(name -> {
			for (Kind kind : values()) if (kind.id().equals(name)) return DataResult.success(kind);
			return DataResult.error(() -> "No contract is a " + name);
		}, Kind::id);

		public String id() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	/**
	 * @param who    an entity type: one that does not exist is skipped
	 * @param each   more of them for every player beyond the first
	 * @param wave   0 for those who are there from the start; those of the others come later, when their {@link Errand} says so
	 * @param health how much more of it than others of their kind
	 */
	public record Party(String who, int count, int each, int wave, double health) {
		static final Codec<Party> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("who").forGetter(Party::who),
				Codec.intRange(0, 16).optionalFieldOf("count", 1).forGetter(Party::count),
				Codec.intRange(0, 16).optionalFieldOf("each", 0).forGetter(Party::each),
				Codec.intRange(0, Waves.COUNT).optionalFieldOf("wave", 0).forGetter(Party::wave),
				Codec.doubleRange(0.5, 5).optionalFieldOf("health", 1.0).forGetter(Party::health)
		).apply(i, Party::new));
	}

	private static final Codec<Side> SIDE = Codec.STRING.comapFlatMap(name -> Side.of(name) == Side.FREE ? DataResult.error(() -> "Nobody gives work for " + name) : DataResult.success(Side.of(name)), Side::id);

	public static final Codec<Contract> CODEC = RecordCodecBuilder.create(i -> i.group(
			SIDE.fieldOf("side").forGetter(Contract::side),
			Codec.STRING.fieldOf("giver").forGetter(Contract::giver),
			Kind.CODEC.fieldOf("kind").forGetter(Contract::kind),
			Codec.intRange(0, ContractRules.RANKS - 1).optionalFieldOf("rank", 0).forGetter(Contract::rank),
			Codec.STRING.optionalFieldOf("where", WILD).forGetter(Contract::where),
			Party.CODEC.listOf().optionalFieldOf("met", List.of()).forGetter(Contract::met),
			Codec.INT.optionalFieldOf("experience", 0).forGetter(Contract::experience),
			Mission.Reward.CODEC.listOf().optionalFieldOf("rewards", List.of()).forGetter(Contract::rewards)
	).apply(i, Contract::new));

	/** What is said of it to those who are called to stop it: they do not see it as the others do. */
	public static String rivalKey(Contract contract) {
		return "contract.mcu.rival." + contract.kind().id() + "." + contract.side().id();
	}

	/** What its texts start with. @param id {@code namespace:name} */
	public static String key(String id) {
		return "contract." + id.replace(':', '.').replace('/', '.');
	}
}

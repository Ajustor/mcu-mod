package com.mcumod.phases.story;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Arrays;
import java.util.Locale;

/**
 * One thing to do.
 *
 * @param target whom, what or where, depending on the kind: a speaker, a structure, an entity type, an item, or the name a
 *               machine gives to its use. Entity types and items also as {@code #tag}
 * @param count  how many of them
 * @param place  where that is, when it is not the target nor where the goal before it was: a structure, or {@code "x,z"}
 * @param world  the dimension of that place
 * @param proof  an advancement that tells it was done before the story knew
 */
public record Goal(Kind kind, String target, int count, String place, String world, String proof) {

	public static final String OVERWORLD = "minecraft:overworld";

	public enum Kind {
		/** Only counts once everything asked before it is done. */
		TALK,
		REACH,
		DEFEAT,
		OBTAIN,
		USE,
		/** Handed over to whoever gives the mission, all at once, and gone from the bag. */
		DELIVER;

		static final Codec<Kind> CODEC = Codec.STRING.xmap(name -> valueOf(name.toUpperCase(Locale.ROOT)), Kind::id);

		public String id() {
			return name().toLowerCase(Locale.ROOT);
		}
	}

	public static final Codec<Goal> CODEC = RecordCodecBuilder.create(i -> i.group(
			Kind.CODEC.fieldOf("kind").forGetter(Goal::kind),
			Codec.STRING.fieldOf("target").forGetter(Goal::target),
			Codec.INT.optionalFieldOf("count", 1).forGetter(Goal::count),
			Codec.STRING.optionalFieldOf("place", "").forGetter(Goal::place),
			Codec.STRING.optionalFieldOf("world", OVERWORLD).forGetter(Goal::world),
			Codec.STRING.optionalFieldOf("proof", "").forGetter(Goal::proof)
	).apply(i, Goal::new));

	public static Goal of(Kind kind, String target, int count) {
		return new Goal(kind, target, count, "", OVERWORLD, "");
	}

	/** Under what it is remembered. */
	public String deed() {
		return deed(kind, target);
	}

	public static String deed(Kind kind, String target) {
		return kind.id() + ":" + target;
	}

	/** x and z of a place given by its coordinates, null for a structure. */
	static int[] fixed(String place) {
		return place.matches("-?\\d+,-?\\d+") ? Arrays.stream(place.split(",")).mapToInt(Integer::parseInt).toArray() : null;
	}
}

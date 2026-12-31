package com.mcumod.phases.story;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.List;

/**
 * What somebody asks for.
 *
 * @param giver      who asks, and what the key of their words starts with
 * @param needs      missions that must be done first: of the same act by their name, of another one as {@code namespace:act/name}
 * @param experience for each hero path of the player, and in the game's own measure for those who have none
 */
public record Mission(String id, String giver, List<Goal> goals, List<String> needs, List<Reward> rewards, int experience, int points) {

	/** @param item its id: one that does not exist, from a mod that left, is skipped */
	public record Reward(String item, int count) {
		public static final Codec<Reward> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("item").forGetter(Reward::item),
				Codec.INT.optionalFieldOf("count", 1).forGetter(Reward::count)
		).apply(i, Reward::new));
	}

	public static final Codec<Mission> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.fieldOf("id").forGetter(Mission::id),
			Codec.STRING.optionalFieldOf("giver", "nick_fury").forGetter(Mission::giver),
			Goal.CODEC.listOf().fieldOf("goals").forGetter(Mission::goals),
			Codec.STRING.listOf().optionalFieldOf("needs", List.of()).forGetter(Mission::needs),
			Reward.CODEC.listOf().optionalFieldOf("rewards", List.of()).forGetter(Mission::rewards),
			Codec.INT.optionalFieldOf("experience", 0).forGetter(Mission::experience),
			Codec.INT.optionalFieldOf("points", 0).forGetter(Mission::points)
	).apply(i, Mission::new));

	public Mission(String id, String giver, List<Goal> goals, List<String> needs, List<Reward> rewards, int experience) {
		this(id, giver, goals, needs, rewards, experience, 0);
	}
}

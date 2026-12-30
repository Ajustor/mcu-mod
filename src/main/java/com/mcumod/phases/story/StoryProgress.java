package com.mcumod.phases.story;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * What a player did that the story cares about, whether or not anybody had asked for it yet, and the missions behind them.
 *
 * @param places where the places they look for are, once found: by structure
 * @param quiet  no reminder on the screen
 */
public record StoryProgress(Map<String, Integer> deeds, Set<String> done, Map<String, Place> places, boolean quiet) {

	public record Place(String world, int x, int z) {
		static final Codec<Place> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.optionalFieldOf("world", Goal.OVERWORLD).forGetter(Place::world),
				Codec.INT.fieldOf("x").forGetter(Place::x),
				Codec.INT.fieldOf("z").forGetter(Place::z)
		).apply(i, Place::new));
	}

	public static final StoryProgress NEW = new StoryProgress(Map.of(), Set.of(), Map.of(), false);

	public static final Codec<StoryProgress> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.unboundedMap(Codec.STRING, Codec.INT).optionalFieldOf("deeds", Map.of()).forGetter(StoryProgress::deeds),
			Codec.STRING.listOf().xmap(Set::copyOf, List::copyOf).optionalFieldOf("done", Set.of()).forGetter(StoryProgress::done),
			Codec.unboundedMap(Codec.STRING, Place.CODEC).optionalFieldOf("places", Map.of()).forGetter(StoryProgress::places),
			Codec.BOOL.optionalFieldOf("quiet", false).forGetter(StoryProgress::quiet)
	).apply(i, StoryProgress::new));

	public StoryProgress {
		deeds = Map.copyOf(deeds);
		done = Set.copyOf(done);
		places = Map.copyOf(places);
	}

	public int deed(String deed) {
		return deeds.getOrDefault(deed, 0);
	}

	public boolean isDone(String mission) {
		return done.contains(mission);
	}

	public StoryProgress add(String deed, int more) {
		return atLeast(deed, deed(deed) + more);
	}

	/** Never less than before: what was had once was had. */
	public StoryProgress atLeast(String deed, int count) {
		if (count <= deed(deed)) return this;
		Map<String, Integer> all = new HashMap<>(deeds);
		all.put(deed, count);
		return new StoryProgress(all, done, places, quiet);
	}

	public StoryProgress finish(String mission) {
		Set<String> all = new HashSet<>(done);
		return all.add(mission) ? new StoryProgress(deeds, all, places, quiet) : this;
	}

	public StoryProgress found(String structure, Place place) {
		Map<String, Place> all = new HashMap<>(places);
		return place.equals(all.put(structure, place)) ? this : new StoryProgress(deeds, done, all, quiet);
	}

	public StoryProgress lost(String structure) {
		Map<String, Place> all = new HashMap<>(places);
		return all.remove(structure) == null ? this : new StoryProgress(deeds, done, all, quiet);
	}

	public StoryProgress quiet(boolean quiet) {
		return new StoryProgress(deeds, done, places, quiet);
	}
}

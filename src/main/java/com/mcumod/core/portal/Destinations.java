package com.mcumod.core.portal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import io.netty.buffer.ByteBuf;
import java.util.ArrayList;
import java.util.List;
import java.util.Optional;
import net.minecraft.network.codec.ByteBufCodecs;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.resources.Identifier;

/**
 * One's own places, and which one the next portal or the Bifrost leads to. Immutable.
 *
 * @param chosen      index in {@code places}, {@link #COORDINATES} or {@link #LAST}
 * @param coordinates last coordinates typed
 * @param last        where one stood when opening one's last portal: replaced by the next one
 * @param realm       where the Bifrost leads instead of the chosen place; portals only know places
 */
public record Destinations(List<Place> places, int chosen, Optional<PortalMark> coordinates, Optional<Identifier> realm, Optional<PortalMark> last) {

	public static final int MAX_PLACES = 24;
	public static final int MAX_NAME = 24;
	public static final int COORDINATES = -1;
	public static final int LAST = -2;
	public static final Destinations NONE = new Destinations(List.of(), COORDINATES, Optional.empty(), Optional.empty(), Optional.empty());

	public record Place(String name, PortalMark at) {

		public static final Codec<Place> CODEC = RecordCodecBuilder.create(i -> i.group(
				Codec.STRING.fieldOf("name").forGetter(Place::name),
				PortalMark.CODEC.fieldOf("at").forGetter(Place::at)
		).apply(i, Place::new));
	}

	public static final Codec<Destinations> CODEC = RecordCodecBuilder.create(i -> i.group(
			Place.CODEC.listOf().fieldOf("places").forGetter(Destinations::places),
			Codec.INT.optionalFieldOf("chosen", COORDINATES).forGetter(Destinations::chosen),
			PortalMark.CODEC.optionalFieldOf("coordinates").forGetter(Destinations::coordinates),
			Identifier.CODEC.optionalFieldOf("realm").forGetter(Destinations::realm),
			PortalMark.CODEC.optionalFieldOf("last").forGetter(Destinations::last)
	).apply(i, Destinations::new));
	public static final StreamCodec<ByteBuf, Destinations> STREAM_CODEC = ByteBufCodecs.fromCodec(CODEC);

	public Destinations {
		places = List.copyOf(places);
		if (chosen < LAST || chosen == LAST && last.isEmpty() || chosen >= places.size()) chosen = COORDINATES;
	}

	/** Where the next portal leads, if anywhere; the Bifrost too unless it has a {@link #realm}. */
	public Optional<PortalMark> target() {
		return chosen == LAST ? last : chosen == COORDINATES ? coordinates : Optional.of(places.get(chosen).at());
	}

	/** Adds a place and chooses it. Unchanged when the list is full. */
	public Destinations add(String name, PortalMark at) {
		if (places.size() >= MAX_PLACES) return this;
		String clean = name.strip();
		if (clean.isEmpty()) clean = at.place().pos().getX() + " " + at.place().pos().getZ();
		if (clean.length() > MAX_NAME) clean = clean.substring(0, MAX_NAME);
		List<Place> next = new ArrayList<>(places);
		next.add(new Place(clean, at));
		return new Destinations(next, next.size() - 1, coordinates, Optional.empty(), last);
	}

	/** A portal was opened from there. */
	public Destinations openedFrom(PortalMark at) {
		return new Destinations(places, chosen, coordinates, realm, Optional.of(at));
	}

	public Destinations remove(int index) {
		if (index == LAST) return new Destinations(places, chosen == LAST ? COORDINATES : chosen, coordinates, realm, Optional.empty());
		if (index < 0 || index >= places.size()) return this;
		List<Place> next = new ArrayList<>(places);
		next.remove(index);
		return new Destinations(next, chosen == index ? COORDINATES : chosen > index ? chosen - 1 : chosen, coordinates, realm, last);
	}

	public Destinations choose(int index) {
		if (index == LAST && last.isPresent()) return new Destinations(places, LAST, coordinates, Optional.empty(), last);
		return index < 0 || index >= places.size() ? this : new Destinations(places, index, coordinates, Optional.empty(), last);
	}

	public Destinations aim(PortalMark at) {
		return new Destinations(places, COORDINATES, Optional.of(at), Optional.empty(), last);
	}

	public Destinations towards(Identifier realm) {
		return new Destinations(places, chosen, coordinates, Optional.of(realm), last);
	}
}

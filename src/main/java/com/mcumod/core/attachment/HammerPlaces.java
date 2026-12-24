package com.mcumod.core.attachment;

import com.mcumod.McuMod;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.resources.Identifier;

/** Where each of Thor's weapons standing somewhere was last seen, by entity: its owner can call it from an unloaded chunk. */
public record HammerPlaces(Map<UUID, Place> hammers) {

	/** @param weapon which of Thor's weapons it is; the first worlds only knew Mjolnir */
	public record Place(UUID owner, GlobalPos at, Identifier weapon) {
		private static final Identifier MJOLNIR = McuMod.id("mjolnir");
		static final Codec<Place> CODEC = RecordCodecBuilder.create(i -> i.group(
				UUIDUtil.STRING_CODEC.fieldOf("owner").forGetter(Place::owner),
				GlobalPos.CODEC.fieldOf("at").forGetter(Place::at),
				Identifier.CODEC.optionalFieldOf("weapon", MJOLNIR).forGetter(Place::weapon)).apply(i, Place::new));
	}

	public static final HammerPlaces NONE = new HammerPlaces(Map.of());
	public static final Codec<HammerPlaces> CODEC = Codec.unboundedMap(UUIDUtil.STRING_CODEC, Place.CODEC).xmap(HammerPlaces::new, HammerPlaces::hammers);

	public HammerPlaces {
		hammers = Map.copyOf(hammers);
	}

	/** @param place null to forget it */
	public HammerPlaces with(UUID hammer, Place place) {
		Map<UUID, Place> next = new HashMap<>(hammers);
		if (place == null) next.remove(hammer);
		else next.put(hammer, place);
		return new HammerPlaces(next);
	}
}

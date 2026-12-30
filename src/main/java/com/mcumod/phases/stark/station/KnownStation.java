package com.mcumod.phases.stark.station;

import com.mcumod.core.suit.SuitDefinition;
import com.mcumod.core.suit.SuitPart;
import com.mcumod.core.suit.SuitPiece;
import com.mcumod.phases.phase2.gear.SuitReport;
import com.mcumod.phases.stark.SuitCharge;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.Optional;
import java.util.UUID;
import net.minecraft.core.BlockPos;
import net.minecraft.core.UUIDUtil;
import net.minecraft.world.item.ItemStack;

/**
 * A station as it was when somebody last saw it.
 *
 * @param suit   id of the one in it, empty without any
 * @param mask   the parts of it that are there, see {@link SuitPart#mask}
 * @param charge of the suit, in FE
 * @param state  of its most worn piece, out of a hundred
 * @param pod    for the ramp of a pod, what it waits for ({@link PodMark}); empty for any other station
 */
public record KnownStation(BlockPos pos, UUID owner, String suit, int mask, long charge, int state, Optional<UUID> pod) {

	public static final Codec<KnownStation> CODEC = RecordCodecBuilder.create(i -> i.group(
			BlockPos.CODEC.fieldOf("pos").forGetter(KnownStation::pos),
			UUIDUtil.CODEC.fieldOf("owner").forGetter(KnownStation::owner),
			Codec.STRING.optionalFieldOf("suit", "").forGetter(KnownStation::suit),
			Codec.INT.optionalFieldOf("parts", 0).forGetter(KnownStation::mask),
			Codec.LONG.optionalFieldOf("charge", 0L).forGetter(KnownStation::charge),
			Codec.INT.optionalFieldOf("state", 0).forGetter(KnownStation::state),
			UUIDUtil.CODEC.optionalFieldOf("pod").forGetter(KnownStation::pod)).apply(i, KnownStation::new));

	/** As it is now. */
	public static KnownStation of(SuitStationBlockEntity station) {
		SuitDefinition suit = station.suit();
		int state = 100;
		for (SuitPiece piece : SuitPiece.values()) {
			ItemStack stack = station.piece(piece);
			if (!stack.isEmpty()) state = Math.min(state, SuitReport.state(stack));
		}
		return new KnownStation(station.getBlockPos().immutable(), station.owner(), suit == null ? "" : suit.id(), SuitPart.mask(station.parts()), SuitCharge.get(station.chest()), suit == null ? 0 : state,
				station instanceof PodStationBlockEntity ramp ? Optional.of(ramp.awaited()) : Optional.empty());
	}

	/** The suit in it only leaves with its pod, for its owner, and no other suit goes there. */
	public boolean isPod() {
		return pod.isPresent();
	}

	public boolean isEmpty() {
		return suit.isEmpty();
	}

	public boolean has(SuitPart part) {
		return (mask >> part.ordinal() & 1) != 0;
	}

	/** Nothing of it is missing. */
	public boolean whole() {
		return SuitPart.of(mask).size() == SuitPart.values().length;
	}

	/** Its torso is there. */
	public boolean battery() {
		return has(SuitPart.TORSO);
	}

	/** Out of the four of a suit. */
	public int pieces() {
		return (int) SuitPart.of(mask).stream().map(SuitPart::piece).distinct().count();
	}
}

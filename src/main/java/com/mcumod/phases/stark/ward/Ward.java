package com.mcumod.phases.stark.ward;

import com.mcumod.core.attachment.GearContents;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.UUIDUtil;

import java.util.UUID;

/**
 * Somebody a suit closed on, or is about to.
 *
 * @param owner whose suit it is, all along
 * @param order when that was asked for, see {@link com.mcumod.core.suit.SuitTask#order}
 * @param own   what they wore before, by piece, as it went into their inventory: looked for there afterwards
 * @param kept  the same for what did not fit in there: the only one there is
 */
public record Ward(UUID owner, String suit, long order, GearContents own, GearContents kept) {

	public static final Codec<Ward> CODEC = RecordCodecBuilder.create(i -> i.group(
			UUIDUtil.CODEC.fieldOf("owner").forGetter(Ward::owner),
			Codec.STRING.fieldOf("suit").forGetter(Ward::suit),
			Codec.LONG.optionalFieldOf("order", 0L).forGetter(Ward::order),
			GearContents.CODEC.optionalFieldOf("own", GearContents.EMPTY).forGetter(Ward::own),
			GearContents.CODEC.optionalFieldOf("kept", GearContents.EMPTY).forGetter(Ward::kept)).apply(i, Ward::new));

	Ward withOwn(GearContents now) {
		return new Ward(owner, suit, order, now, kept);
	}

	Ward withKept(GearContents now) {
		return new Ward(owner, suit, order, own, now);
	}
}

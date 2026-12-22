package com.mcumod.core.portal;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import net.minecraft.core.GlobalPos;

/** A memorised place and the way one was facing there. */
public record PortalMark(GlobalPos place, float yaw) {

	public static final Codec<PortalMark> CODEC = RecordCodecBuilder.create(i -> i.group(
			GlobalPos.CODEC.fieldOf("place").forGetter(PortalMark::place),
			Codec.FLOAT.fieldOf("yaw").forGetter(PortalMark::yaw)
	).apply(i, PortalMark::new));
}

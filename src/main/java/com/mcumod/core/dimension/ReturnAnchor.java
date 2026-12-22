package com.mcumod.core.dimension;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;

/** Where and when to go back to. Saved with the entity before it leaves, so nobody can be stranded. */
public record ReturnAnchor(String dimension, double x, double y, double z, float yRot, float xRot, long expiresAt) {

	public static final Codec<ReturnAnchor> CODEC = RecordCodecBuilder.create(i -> i.group(
			Codec.STRING.fieldOf("dimension").forGetter(ReturnAnchor::dimension),
			Codec.DOUBLE.fieldOf("x").forGetter(ReturnAnchor::x),
			Codec.DOUBLE.fieldOf("y").forGetter(ReturnAnchor::y),
			Codec.DOUBLE.fieldOf("z").forGetter(ReturnAnchor::z),
			Codec.FLOAT.fieldOf("yaw").forGetter(ReturnAnchor::yRot),
			Codec.FLOAT.fieldOf("pitch").forGetter(ReturnAnchor::xRot),
			Codec.LONG.fieldOf("expires_at").forGetter(ReturnAnchor::expiresAt)
	).apply(i, ReturnAnchor::new));
}

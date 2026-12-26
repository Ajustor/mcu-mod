package com.mcumod.phases.phase2.astral;

import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;

/**
 * A mind out of its body.
 *
 * @param body   the sleeping body
 * @param place  where it lies
 * @param mode   game mode to give back, by id
 * @param health health of the body
 * @param reach  how far from it one can go, in blocks
 */
public record AstralState(UUID body, GlobalPos place, int mode, float health, int reach) {

	public static final Codec<AstralState> CODEC = RecordCodecBuilder.create(i -> i.group(
			UUIDUtil.CODEC.fieldOf("body").forGetter(AstralState::body),
			GlobalPos.CODEC.fieldOf("place").forGetter(AstralState::place),
			Codec.INT.fieldOf("mode").forGetter(AstralState::mode),
			Codec.FLOAT.fieldOf("health").forGetter(AstralState::health),
			Codec.INT.fieldOf("reach").forGetter(AstralState::reach)).apply(i, AstralState::new));

	AstralState hurt(float now) {
		return new AstralState(body, place, mode, now, reach);
	}
}

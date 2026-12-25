package com.mcumod.phases.phase2.synth;

import com.mcumod.core.attachment.HeroProfile;
import com.mojang.serialization.Codec;
import com.mojang.serialization.codecs.RecordCodecBuilder;
import java.util.UUID;
import net.minecraft.core.GlobalPos;
import net.minecraft.core.UUIDUtil;

/**
 * What somebody left behind when their mind went into a synthetic body: where it lies, and who they were.
 *
 * @param vigour share of their health they had, 0 to 1
 * @param state  what is going on with it: one of the constants
 */
public record OwnBody(HeroProfile profile, GlobalPos place, UUID body, float vigour, int food, int state) {

	/** Asleep; its mind is on its way back; the same because the synthetic body was destroyed; dead or gone. */
	public static final int ASLEEP = 0, WAKING = 1, FLEEING = 2, LOST = 3;

	public static final Codec<OwnBody> CODEC = RecordCodecBuilder.create(i -> i.group(
			HeroProfile.CODEC.fieldOf("profile").forGetter(OwnBody::profile),
			GlobalPos.CODEC.fieldOf("place").forGetter(OwnBody::place),
			UUIDUtil.CODEC.fieldOf("body").forGetter(OwnBody::body),
			Codec.FLOAT.fieldOf("vigour").forGetter(OwnBody::vigour),
			Codec.INT.fieldOf("food").forGetter(OwnBody::food),
			Codec.INT.optionalFieldOf("state", ASLEEP).forGetter(OwnBody::state)).apply(i, OwnBody::new));

	OwnBody now(int state) {
		return new OwnBody(profile, place, body, vigour, food, state);
	}

	boolean isReturning() {
		return state == WAKING || state == FLEEING;
	}
}

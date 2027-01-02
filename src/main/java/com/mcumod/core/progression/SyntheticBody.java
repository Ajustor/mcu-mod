package com.mcumod.core.progression;

import com.mcumod.core.attachment.McuAttachments;
import java.util.Set;
import net.minecraft.world.entity.LivingEntity;

/** A mind in a body that was built. What was in the blood or in the chest stayed behind; what was learnt came along. */
public final class SyntheticBody {

	public static final int HUMAN = 0, VISION = 1, ULTRON = 2, /** Ultron again, in the body made for Vision. 3 is a drone: nobody is in one. */ INFINITE = 4;
	/** Paths one follows with one's mind. */
	public static final Set<String> LEARNT = Set.of("mystic", "agent", "ant_man", "octopus", "loki");

	private static final float WORN = 1.5f;

	private SyntheticBody() {
	}

	/** Which one, {@link #HUMAN} for everybody else. Known by both sides. */
	public static int of(LivingEntity player) {
		return player.getAttachedOrElse(McuAttachments.SYNTHETIC, HUMAN);
	}

	/** How much longer what this body does takes it, torn as it is. */
	public static float slowness(LivingEntity player) {
		return is(player) && player.getHealth() < player.getMaxHealth() / 2 ? WORN : 1f;
	}

	/** Whichever body he is in. */
	public static boolean isUltron(LivingEntity player) {
		return of(player) == ULTRON || of(player) == INFINITE;
	}

	/** The body made for Vision, whoever is awake in it: it can do there what it always could. */
	public static boolean isVisions(LivingEntity player) {
		return of(player) == VISION || of(player) == INFINITE;
	}

	public static boolean is(LivingEntity player) {
		return of(player) != HUMAN;
	}
}
